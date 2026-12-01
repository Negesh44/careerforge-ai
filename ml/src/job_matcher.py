"""Semantic job matching service using Sentence Transformers and cosine similarity."""

from collections import OrderedDict
import hashlib
import logging
from typing import Any

import numpy as np

logger = logging.getLogger(__name__)

DEFAULT_MATCHER_MODEL = "all-MiniLM-L6-v2"


class MatcherUnavailableError(RuntimeError):
    """Raised when the Sentence Transformer model cannot be loaded or is unavailable."""


class JobMatcherService:
    """Encodes profile and job description texts and computes cosine similarity."""

    def __init__(
        self,
        model_name: str = DEFAULT_MATCHER_MODEL,
        max_cache_size: int = 512,
    ) -> None:
        self.model_name = model_name
        self.max_cache_size = max_cache_size
        self._model: Any = None
        self._job_embedding_cache: OrderedDict[str, np.ndarray] = OrderedDict()

    @property
    def is_loaded(self) -> bool:
        return self._model is not None

    def load(self) -> None:
        try:
            from sentence_transformers import SentenceTransformer

            self._model = SentenceTransformer(self.model_name)
            logger.info("Loaded Sentence Transformer model '%s'", self.model_name)
        except Exception as exc:
            self._model = None
            raise MatcherUnavailableError(
                f"Failed to load Sentence Transformer model '{self.model_name}': {type(exc).__name__}"
            ) from exc

    def _encode_normalized(self, text: str) -> np.ndarray:
        embedding = self._model.encode(text, normalize_embeddings=True)
        vec = np.asarray(embedding, dtype=np.float32)
        norm = float(np.linalg.norm(vec))
        if norm > 0.0:
            vec = vec / norm
        return vec

    def _get_or_encode_job(self, job_description: str) -> np.ndarray:
        cache_key = hashlib.sha256(job_description.encode("utf-8")).hexdigest()
        if cache_key in self._job_embedding_cache:
            self._job_embedding_cache.move_to_end(cache_key)
            return self._job_embedding_cache[cache_key]

        vec = self._encode_normalized(job_description)
        self._job_embedding_cache[cache_key] = vec
        if len(self._job_embedding_cache) > self.max_cache_size:
            self._job_embedding_cache.popitem(last=False)
        return vec

    def match(self, profile_text: str, job_description: str) -> dict[str, float]:
        if self._model is None:
            raise MatcherUnavailableError("Job matching model is currently unavailable")

        profile_vec = self._encode_normalized(profile_text)
        job_vec = self._get_or_encode_job(job_description)

        raw_cosine = float(np.dot(profile_vec, job_vec))
        # Clamp negative cosine similarity to 0.0 for a consistent [0.0, 1.0] -> [0.0, 100.0] UI score.
        clamped_similarity = max(0.0, min(1.0, raw_cosine))

        return {
            "similarity_score": round(clamped_similarity, 4),
            "match_percentage": round(clamped_similarity * 100.0, 1),
        }
