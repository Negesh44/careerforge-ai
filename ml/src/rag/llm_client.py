"""Configurable, provider-agnostic LLM client driven by environment variables."""

from dataclasses import dataclass
import logging
import os

import httpx

logger = logging.getLogger(__name__)

PLACEHOLDER_MARKERS = {"", "...", "your-api-key", "change_me", "changeme", "none", "null"}


class LlmConfigurationError(RuntimeError):
    """Raised when required LLM environment configuration is missing or invalid."""


class LlmProviderError(RuntimeError):
    """Raised when the configured LLM provider returns an error or invalid payload."""


@dataclass(frozen=True)
class LlmConfig:
    provider: str
    model: str
    api_key: str
    base_url: str
    timeout_seconds: float

    @classmethod
    def from_env(cls) -> "LlmConfig":
        provider = os.getenv("LLM_PROVIDER", "").strip().lower()
        model = os.getenv("LLM_MODEL", "").strip()
        api_key = os.getenv("LLM_API_KEY", "").strip()
        base_url = os.getenv("LLM_BASE_URL", "").strip()
        raw_timeout = os.getenv("LLM_TIMEOUT_SECONDS", "20").strip()

        try:
            timeout_seconds = max(5.0, float(raw_timeout))
        except ValueError:
            timeout_seconds = 20.0

        return cls(
            provider=provider,
            model=model,
            api_key=api_key,
            base_url=base_url,
            timeout_seconds=timeout_seconds,
        )

    def validate(self) -> None:
        if self.provider.lower() in PLACEHOLDER_MARKERS:
            raise LlmConfigurationError("LLM_PROVIDER is not configured")
        if self.model.lower() in PLACEHOLDER_MARKERS:
            raise LlmConfigurationError("LLM_MODEL is not configured")
        if self.provider != "ollama" and self.api_key.lower() in PLACEHOLDER_MARKERS:
            raise LlmConfigurationError("LLM_API_KEY is not configured")


class LlmClient:
    """Calls the configured LLM provider over HTTP without hardcoding secrets."""

    def __init__(self, config: LlmConfig | None = None) -> None:
        self._explicit_config = config

    def _get_config(self) -> LlmConfig:
        return self._explicit_config or LlmConfig.from_env()

    @property
    def is_configured(self) -> bool:
        try:
            self._get_config().validate()
            return True
        except LlmConfigurationError:
            return False

    def validate_configured(self) -> None:
        self._get_config().validate()

    def generate(self, system_prompt: str, messages: list[dict[str, str]]) -> str:
        config = self._get_config()
        config.validate()

        provider = config.provider
        if provider in {"openai", "openai_compatible", "groq"}:
            return self._call_openai_compatible(config, system_prompt, messages)
        if provider == "gemini":
            return self._call_gemini(config, system_prompt, messages)
        if provider == "anthropic":
            return self._call_anthropic(config, system_prompt, messages)
        if provider == "ollama":
            return self._call_ollama(config, system_prompt, messages)

        raise LlmConfigurationError(f"Unsupported LLM_PROVIDER: {config.provider}")

    def _call_openai_compatible(
        self,
        config: LlmConfig,
        system_prompt: str,
        messages: list[dict[str, str]],
    ) -> str:
        default_base = (
            "https://api.groq.com/openai/v1"
            if config.provider == "groq"
            else "https://api.openai.com/v1"
        )
        base_url = (config.base_url or default_base).rstrip("/")
        url = f"{base_url}/chat/completions"

        payload = {
            "model": config.model,
            "temperature": 0.2,
            "messages": [{"role": "system", "content": system_prompt}, *messages],
        }
        headers = {
            "Authorization": f"Bearer {config.api_key}",
            "Content-Type": "application/json",
        }
        data = self._post_json(url, payload, headers, config.timeout_seconds)
        try:
            content = data["choices"][0]["message"]["content"]
        except (KeyError, IndexError, TypeError) as exc:
            raise LlmProviderError("Malformed response payload from LLM provider") from exc

        return self._require_non_empty_text(content)

    def _call_gemini(
        self,
        config: LlmConfig,
        system_prompt: str,
        messages: list[dict[str, str]],
    ) -> str:
        base_url = (config.base_url or "https://generativelanguage.googleapis.com/v1beta").rstrip("/")
        url = f"{base_url}/models/{config.model}:generateContent"

        contents = [
            {
                "role": "model" if msg["role"] == "assistant" else "user",
                "parts": [{"text": msg["content"]}],
            }
            for msg in messages
        ]
        payload = {
            "system_instruction": {"parts": [{"text": system_prompt}]},
            "contents": contents,
            "generationConfig": {"temperature": 0.2},
        }
        headers = {
            "x-goog-api-key": config.api_key,
            "Content-Type": "application/json",
        }
        data = self._post_json(url, payload, headers, config.timeout_seconds)
        try:
            parts = data["candidates"][0]["content"]["parts"]
            content = "".join(part.get("text", "") for part in parts)
        except (KeyError, IndexError, TypeError) as exc:
            raise LlmProviderError("Malformed response payload from Gemini provider") from exc

        return self._require_non_empty_text(content)

    def _call_anthropic(
        self,
        config: LlmConfig,
        system_prompt: str,
        messages: list[dict[str, str]],
    ) -> str:
        base_url = (config.base_url or "https://api.anthropic.com/v1").rstrip("/")
        url = f"{base_url}/messages"
        payload = {
            "model": config.model,
            "max_tokens": 1024,
            "temperature": 0.2,
            "system": system_prompt,
            "messages": messages,
        }
        headers = {
            "x-api-key": config.api_key,
            "anthropic-version": "2023-06-01",
            "Content-Type": "application/json",
        }
        data = self._post_json(url, payload, headers, config.timeout_seconds)
        try:
            blocks = data["content"]
            content = "".join(block.get("text", "") for block in blocks if block.get("type") == "text")
        except (KeyError, TypeError) as exc:
            raise LlmProviderError("Malformed response payload from Anthropic provider") from exc

        return self._require_non_empty_text(content)

    def _call_ollama(
        self,
        config: LlmConfig,
        system_prompt: str,
        messages: list[dict[str, str]],
    ) -> str:
        base_url = (config.base_url or "http://localhost:11434").rstrip("/")
        url = f"{base_url}/api/chat"
        payload = {
            "model": config.model,
            "stream": False,
            "messages": [{"role": "system", "content": system_prompt}, *messages],
        }
        headers = {"Content-Type": "application/json"}
        data = self._post_json(url, payload, headers, config.timeout_seconds)
        try:
            content = data["message"]["content"]
        except (KeyError, TypeError) as exc:
            raise LlmProviderError("Malformed response payload from Ollama provider") from exc

        return self._require_non_empty_text(content)

    def _post_json(
        self,
        url: str,
        payload: dict,
        headers: dict[str, str],
        timeout_seconds: float,
    ) -> dict:
        try:
            with httpx.Client(timeout=timeout_seconds) as client:
                response = client.post(url, json=payload, headers=headers)
            response.raise_for_status()
            return response.json()
        except httpx.TimeoutException as exc:
            logger.warning("LLM provider request timed out after %.1fs", timeout_seconds)
            raise LlmProviderError("LLM provider request timed out") from exc
        except httpx.HTTPStatusError as exc:
            logger.warning("LLM provider returned HTTP status %d", exc.response.status_code)
            raise LlmProviderError(f"LLM provider error (HTTP {exc.response.status_code})") from exc
        except httpx.HTTPError as exc:
            logger.warning("LLM provider HTTP transport error: %s", type(exc).__name__)
            raise LlmProviderError("Unable to reach configured LLM provider") from exc
        except ValueError as exc:
            raise LlmProviderError("LLM provider returned invalid JSON") from exc

    @staticmethod
    def _require_non_empty_text(content: str | None) -> str:
        text = (content or "").strip()
        if not text:
            raise LlmProviderError("LLM provider returned an empty response")
        return text
