from pathlib import Path
import sys

from fastapi.testclient import TestClient
import numpy as np
import pytest

ML_ROOT = Path(__file__).resolve().parent.parent
if str(ML_ROOT) not in sys.path:
    sys.path.insert(0, str(ML_ROOT))

from app import app  # noqa: E402
from src.rag.chunking import build_knowledge_chunks, chunk_text, load_documents  # noqa: E402
from src.rag.llm_client import LlmClient, LlmConfig, LlmConfigurationError  # noqa: E402
from src.rag.prompts import SYSTEM_PROMPT, build_rag_messages  # noqa: E402
from src.rag.rag_service import RagService  # noqa: E402
from src.rag.vector_store import RagVectorStore, VectorStoreUnavailableError  # noqa: E402


class FakeEmbeddingModel:
    """Deterministic lightweight embedder for fast, offline RAG unit tests."""

    def encode(self, texts, normalize_embeddings=True):
        vectors = []
        for text in texts:
            lowered = text.lower()
            vec = np.array(
                [
                    1.0 if ("ats" in lowered or "resume" in lowered) else 0.05,
                    1.0 if ("dp" in lowered or "dynamic programming" in lowered or "dsa" in lowered) else 0.05,
                    1.0 if ("star" in lowered or "interview" in lowered) else 0.05,
                    1.0 if ("ai" in lowered or "ml" in lowered or "rag" in lowered) else 0.05,
                ],
                dtype=np.float32,
            )
            if normalize_embeddings:
                vec = vec / np.linalg.norm(vec)
            vectors.append(vec)
        return np.vstack(vectors)


class StubLlmClient(LlmClient):
    def __init__(self, reply: str = "Use STAR stories and prioritize Dynamic Programming practice.") -> None:
        super().__init__(
            config=LlmConfig(
                provider="openai",
                model="gpt-4o-mini",
                api_key="test-key-value",
                base_url="",
                timeout_seconds=10.0,
            )
        )
        self.reply = reply
        self.captured_system = ""
        self.captured_messages = []

    def generate(self, system_prompt: str, messages: list[dict[str, str]]) -> str:
        self.captured_system = system_prompt
        self.captured_messages = messages
        return self.reply


def test_load_documents_and_chunking_from_knowledge_base():
    kb_dir = ML_ROOT / "knowledge_base"
    docs = load_documents(kb_dir)
    assert len(docs) >= 20

    doc_count, chunks = build_knowledge_chunks(kb_dir, chunk_size=450, overlap=80)
    assert doc_count == len(docs)
    assert len(chunks) >= doc_count
    sample = chunks[0]
    assert {"text", "document", "category", "topic", "source", "chunk_index"}.issubset(sample.keys())


def test_chunk_text_validates_bounds_and_preserves_overlap():
    text = "Sentence one about ATS resumes.\n\n" + ("word " * 120)
    chunks = chunk_text(text, chunk_size=200, overlap=40)
    assert len(chunks) >= 2
    with pytest.raises(ValueError):
        chunk_text(text, chunk_size=100, overlap=100)


def test_vector_store_embedding_build_save_load_and_retrieve(tmp_path: Path):
    chunks = [
        {
            "text": "ATS resumes perform better with single column text based PDFs and clear headings.",
            "document": "resume/ats-optimization.md",
            "category": "Resume",
            "topic": "Resume ATS Optimization",
            "source": "Resume / Resume ATS Optimization",
            "chunk_index": 0,
        },
        {
            "text": "Dynamic Programming breaks overlapping subproblems into base cases and transitions.",
            "document": "dsa/dynamic-programming.md",
            "category": "DSA",
            "topic": "Dynamic Programming",
            "source": "DSA / Dynamic Programming",
            "chunk_index": 0,
        },
    ]

    store = RagVectorStore(vector_store_dir=tmp_path, embedding_model=FakeEmbeddingModel())
    stats = store.build_and_save(chunks)
    assert stats["chunks"] == 2
    assert stats["dimension"] == 4
    assert (tmp_path / "index.faiss").exists()
    assert (tmp_path / "metadata.json").exists()

    reloaded = RagVectorStore(vector_store_dir=tmp_path, embedding_model=FakeEmbeddingModel())
    reloaded.load_index()
    hits = reloaded.retrieve("How do I optimize my resume for ATS?", top_k=2, min_score=0.5)
    assert len(hits) >= 1
    assert hits[0]["document"] == "resume/ats-optimization.md"
    assert 0.0 <= hits[0]["score"] <= 1.0

    # Empty query must raise ValueError
    with pytest.raises(ValueError):
        reloaded.retrieve("   ")


def test_missing_vector_index_raises_unavailable_error(tmp_path: Path):
    store = RagVectorStore(vector_store_dir=tmp_path / "missing", embedding_model=FakeEmbeddingModel())
    with pytest.raises(VectorStoreUnavailableError):
        store.load_index()
    with pytest.raises(VectorStoreUnavailableError):
        store.retrieve("How should I prepare DSA?")


def test_build_rag_messages_includes_context_user_metrics_and_grounding_rules():
    chunks = [
        {
            "text": "Practice 1D DP before 2D DP.",
            "source": "DSA / Dynamic Programming",
            "score": 0.91,
        }
    ]
    user_ctx = {
        "dsa_readiness_score": 54,
        "dsa_readiness_level": "DEVELOPING",
        "weak_dsa_topics": ["Dynamic Programming"],
        "resume_ats_score": 78.0,
        "skills": ["Java", "Spring Boot", "Python"],
        "matched_job_roles": ["Software Engineer"],
    }
    history = [{"role": "user", "content": "Hi"}, {"role": "assistant", "content": "Hello!"}]

    system_prompt, messages = build_rag_messages(
        question="What should I focus on next?",
        retrieved_chunks=chunks,
        user_context=user_ctx,
        history=history,
    )
    assert system_prompt == SYSTEM_PROMPT
    assert "Do NOT promise or guarantee job placement" in system_prompt
    assert len(messages) == 3
    final_prompt = messages[-1]["content"]
    assert "Practice 1D DP before 2D DP." in final_prompt
    assert "Dynamic Programming" in final_prompt
    assert "Latest Resume ATS Score: 78.0/100" in final_prompt


def test_missing_llm_configuration_raises_gracefully(monkeypatch, tmp_path: Path):
    monkeypatch.delenv("LLM_PROVIDER", raising=False)
    monkeypatch.delenv("LLM_MODEL", raising=False)
    monkeypatch.delenv("LLM_API_KEY", raising=False)

    store = RagVectorStore(vector_store_dir=tmp_path, embedding_model=FakeEmbeddingModel())
    store.build_and_save(
        [
            {
                "text": "ATS tips",
                "document": "resume/ats.md",
                "category": "Resume",
                "topic": "ATS",
                "source": "Resume / ATS",
                "chunk_index": 0,
            }
        ]
    )
    rag_service = RagService(vector_store=store, llm_client=LlmClient())

    with pytest.raises(LlmConfigurationError):
        rag_service.chat("How to improve ATS?")


def test_fastapi_career_chat_endpoint_success_and_missing_config(monkeypatch, tmp_path: Path):
    store = RagVectorStore(vector_store_dir=tmp_path, embedding_model=FakeEmbeddingModel())
    store.build_and_save(
        [
            {
                "text": "Use single-column text-based PDFs for ATS compatibility.",
                "document": "resume/ats-optimization.md",
                "category": "Resume",
                "topic": "Resume ATS Optimization",
                "source": "Resume / Resume ATS Optimization",
                "chunk_index": 0,
            }
        ]
    )

    stub_llm = StubLlmClient("Based on your CareerForge profile and Resume ATS guide, keep a clean 1-column PDF.")
    original_rag = getattr(app.state, "rag_service", None)
    try:
        app.state.rag_service = RagService(vector_store=store, llm_client=stub_llm)
        with TestClient(app) as client:
            ok_resp = client.post(
                "/api/v1/career/chat",
                json={
                    "message": "What makes a resume ATS friendly?",
                    "top_k": 3,
                    "user_context": {"resume_ats_score": 81.0, "skills": ["Java", "React"]},
                },
            )
            assert ok_resp.status_code == 200
            body = ok_resp.json()
            assert "1-column PDF" in body["answer"]
            assert len(body["sources"]) == 1
            assert body["sources"][0]["source"] == "Resume / Resume ATS Optimization"

            # Blank message rejected
            bad_resp = client.post("/api/v1/career/chat", json={"message": "   "})
            assert bad_resp.status_code == 422

        # Missing LLM config yields 503 cleanly
        monkeypatch.delenv("LLM_PROVIDER", raising=False)
        monkeypatch.delenv("LLM_MODEL", raising=False)
        monkeypatch.delenv("LLM_API_KEY", raising=False)
        app.state.rag_service = RagService(vector_store=store, llm_client=LlmClient())
        with TestClient(app) as client:
            unconfigured_resp = client.post(
                "/api/v1/career/chat",
                json={"message": "What makes a resume ATS friendly?"},
            )
            assert unconfigured_resp.status_code == 503
            assert "not configured" in unconfigured_resp.json()["message"].lower()
    finally:
        app.state.rag_service = original_rag
