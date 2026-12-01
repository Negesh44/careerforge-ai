"""FAISS vector store management and semantic chunk retrieval."""

import json
import logging
from pathlib import Path
from typing import Any

import faiss
import numpy as np

logger = logging.getLogger(__name__)

DEFAULT_EMBEDDING_MODEL = "all-MiniLM-L6-v2"
INDEX_FILENAME = "index.faiss"
METADATA_FILENAME = "metadata.json"


class VectorStoreUnavailableError(RuntimeError):
    """Raised when the FAISS index, metadata, or embedding model is unavailable."""


class RagVectorStore:
    """Stores normalized chunk embeddings in FAISS and retrieves top-K relevant passages."""

    def __init__(
        self,
        vector_store_dir: Path,
        model_name: str = DEFAULT_EMBEDDING_MODEL,
        embedding_model: Any = None,
    ) -> None:
        self.vector_store_dir = Path(vector_store_dir)
        self.model_name = model_name
        self._model = embedding_model
        self._index: faiss.Index | None = None
        self._chunks: list[dict[str, Any]] = []
        self._dimension: int | None = None

    @property
    def is_loaded(self) -> bool:
        return self._index is not None and self._model is not None and len(self._chunks) > 0

    @property
    def dimension(self) -> int | None:
        return self._dimension

    @property
    def chunk_count(self) -> int:
        return len(self._chunks)

    def set_embedding_model(self, embedding_model: Any) -> None:
        self._model = embedding_model

    def load_embedding_model(self) -> Any:
        if self._model is not None:
            return self._model
        try:
            from sentence_transformers import SentenceTransformer

            self._model = SentenceTransformer(self.model_name)
            logger.info("Loaded RAG embedding model '%s'", self.model_name)
            return self._model
        except Exception as exc:
            raise VectorStoreUnavailableError(
                f"Failed to load embedding model '{self.model_name}': {type(exc).__name__}"
            ) from exc

    def embed_texts(self, texts: list[str]) -> np.ndarray:
        if not texts:
            return np.empty((0, 0), dtype=np.float32)

        model = self.load_embedding_model()
        raw_embeddings = model.encode(texts, normalize_embeddings=True)
        vectors = np.asarray(raw_embeddings, dtype=np.float32)
        if vectors.ndim == 1:
            vectors = vectors.reshape(1, -1)

        norms = np.linalg.norm(vectors, axis=1, keepdims=True)
        norms = np.where(norms > 0.0, norms, 1.0)
        return (vectors / norms).astype(np.float32)

    def build_and_save(self, chunks: list[dict[str, Any]]) -> dict[str, int]:
        if not chunks:
            raise ValueError("Cannot build vector store from empty chunk list")

        texts = [chunk["text"] for chunk in chunks]
        vectors = self.embed_texts(texts)
        dimension = int(vectors.shape[1])

        index = faiss.IndexFlatIP(dimension)
        index.add(vectors)

        self.vector_store_dir.mkdir(parents=True, exist_ok=True)
        index_path = self.vector_store_dir / INDEX_FILENAME
        metadata_path = self.vector_store_dir / METADATA_FILENAME

        faiss.write_index(index, str(index_path))
        metadata_payload = {
            "model_name": self.model_name,
            "dimension": dimension,
            "chunk_count": len(chunks),
            "chunks": chunks,
        }
        metadata_path.write_text(json.dumps(metadata_payload, indent=2), encoding="utf-8")

        self._index = index
        self._chunks = list(chunks)
        self._dimension = dimension

        return {"chunks": len(chunks), "dimension": dimension}

    def load_index(self) -> None:
        index_path = self.vector_store_dir / INDEX_FILENAME
        metadata_path = self.vector_store_dir / METADATA_FILENAME

        if not index_path.exists() or not metadata_path.exists():
            raise VectorStoreUnavailableError(
                f"Vector store files missing at '{self.vector_store_dir}'. Run ingest_knowledge_base.py first."
            )

        try:
            self.load_embedding_model()
            index = faiss.read_index(str(index_path))
            metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
            chunks = metadata.get("chunks", [])
            if not isinstance(chunks, list) or len(chunks) == 0 or index.ntotal != len(chunks):
                raise VectorStoreUnavailableError("Vector store metadata is inconsistent or empty")

            self._index = index
            self._chunks = chunks
            self._dimension = int(metadata.get("dimension") or index.d)
            logger.info(
                "Loaded FAISS vector store from '%s' (%d chunks, dim=%d)",
                self.vector_store_dir,
                len(self._chunks),
                self._dimension,
            )
        except VectorStoreUnavailableError:
            self._index = None
            self._chunks = []
            raise
        except Exception as exc:
            self._index = None
            self._chunks = []
            raise VectorStoreUnavailableError(
                f"Failed to load FAISS vector store: {type(exc).__name__}"
            ) from exc

    def retrieve(
        self,
        query: str,
        top_k: int = 5,
        min_score: float = 0.22,
    ) -> list[dict[str, Any]]:
        if query is None or not query.strip():
            raise ValueError("Query must not be empty")
        if top_k <= 0:
            raise ValueError("top_k must be positive")
        if not self.is_loaded:
            raise VectorStoreUnavailableError("Vector store index is not loaded")

        query_vec = self.embed_texts([query.strip()])
        search_k = min(top_k, self._index.ntotal)
        scores, indices = self._index.search(query_vec, search_k)

        results: list[dict[str, Any]] = []
        for raw_score, idx in zip(scores[0], indices[0]):
            if idx < 0 or idx >= len(self._chunks):
                continue
            clamped_score = max(0.0, min(1.0, float(raw_score)))
            if clamped_score < min_score:
                continue

            chunk = self._chunks[idx]
            results.append(
                {
                    "text": chunk["text"],
                    "score": round(clamped_score, 4),
                    "document": chunk["document"],
                    "category": chunk["category"],
                    "topic": chunk["topic"],
                    "source": chunk["source"],
                    "chunk_index": chunk["chunk_index"],
                }
            )

        return results
