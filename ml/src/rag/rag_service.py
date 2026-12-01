"""RAG orchestration service combining FAISS retrieval, grounded prompting, and LLM generation."""

from typing import Any

from src.rag.llm_client import LlmClient
from src.rag.prompts import build_rag_messages
from src.rag.vector_store import RagVectorStore


class RagService:
    """Answers placement and career questions grounded in CareerForge knowledge base & user context."""

    def __init__(
        self,
        vector_store: RagVectorStore,
        llm_client: LlmClient,
        default_top_k: int = 5,
        min_score: float = 0.22,
    ) -> None:
        self.vector_store = vector_store
        self.llm_client = llm_client
        self.default_top_k = default_top_k
        self.min_score = min_score

    @property
    def is_ready(self) -> bool:
        return self.vector_store.is_loaded

    @property
    def is_llm_configured(self) -> bool:
        return self.llm_client.is_configured

    def chat(
        self,
        message: str,
        top_k: int | None = None,
        history: list[dict[str, str]] | None = None,
        user_context: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
        cleaned_message = (message or "").strip()
        if not cleaned_message:
            raise ValueError("Message must not be empty")

        # Validate LLM config first so missing API keys report a clean configuration error.
        self.llm_client.validate_configured()

        effective_top_k = top_k if top_k is not None else self.default_top_k
        retrieved = self.vector_store.retrieve(
            cleaned_message,
            top_k=effective_top_k,
            min_score=self.min_score,
        )

        system_prompt, prompt_messages = build_rag_messages(
            question=cleaned_message,
            retrieved_chunks=retrieved,
            user_context=user_context,
            history=history,
        )

        answer = self.llm_client.generate(system_prompt, prompt_messages)
        sources = self._deduplicate_sources(retrieved)

        return {
            "answer": answer,
            "sources": sources,
        }

    @staticmethod
    def _deduplicate_sources(retrieved_chunks: list[dict[str, Any]]) -> list[dict[str, Any]]:
        seen_documents: dict[str, dict[str, Any]] = {}
        for chunk in retrieved_chunks:
            doc = chunk["document"]
            existing = seen_documents.get(doc)
            if existing is None or chunk["score"] > existing["score"]:
                seen_documents[doc] = {
                    "document": doc,
                    "topic": chunk["topic"],
                    "category": chunk["category"],
                    "source": chunk["source"],
                    "score": chunk["score"],
                }
        return sorted(seen_documents.values(), key=lambda item: item["score"], reverse=True)
