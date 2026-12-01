"""CLI script to ingest CareerForge Markdown documents into a local FAISS vector store."""

import os
from pathlib import Path
import sys

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from src.rag.chunking import build_knowledge_chunks  # noqa: E402
from src.rag.vector_store import DEFAULT_EMBEDDING_MODEL, RagVectorStore  # noqa: E402


def main() -> None:
    knowledge_base_dir = ML_ROOT / "knowledge_base"
    vector_store_dir = Path(os.getenv("RAG_VECTOR_STORE_PATH", str(ML_ROOT / "vector_store")))
    model_name = os.getenv("RAG_EMBEDDING_MODEL", DEFAULT_EMBEDDING_MODEL)

    doc_count, chunks = build_knowledge_chunks(knowledge_base_dir, chunk_size=550, overlap=100)
    if doc_count == 0 or not chunks:
        raise RuntimeError(f"No knowledge base documents found under '{knowledge_base_dir}'")

    store = RagVectorStore(vector_store_dir=vector_store_dir, model_name=model_name)
    stats = store.build_and_save(chunks)

    print(f"Documents: {doc_count}")
    print(f"Chunks: {stats['chunks']}")
    print(f"Vector dimension: {stats['dimension']}")
    print(f"Vector store path: {vector_store_dir}")


if __name__ == "__main__":
    main()
