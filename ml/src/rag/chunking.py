"""Document loading, text cleaning, and overlapping chunking for the knowledge base."""

from pathlib import Path
import re
from typing import Any

SUPPORTED_EXTENSIONS = {".md", ".txt"}

CATEGORY_LABELS = {
    "dsa": "DSA",
    "resume": "Resume",
    "interview": "Interview",
    "career": "Career",
    "placement": "Placement",
}

TOKEN_UPPER_OVERRIDES = {
    "dsa": "DSA",
    "ats": "ATS",
    "ai": "AI",
    "ml": "ML",
    "hr": "HR",
    "bst": "BST",
    "star": "STAR",
    "dp": "DP",
    "devops": "DevOps",
}


def format_category(folder_name: str) -> str:
    lowered = folder_name.strip().lower()
    return CATEGORY_LABELS.get(lowered, folder_name.replace("-", " ").title())


def format_topic_from_filename(stem: str) -> str:
    words = [part for part in re.split(r"[-_]+", stem.strip()) if part]
    formatted: list[str] = []
    for word in words:
        lower = word.lower()
        if lower in TOKEN_UPPER_OVERRIDES:
            formatted.append(TOKEN_UPPER_OVERRIDES[lower])
        elif lower in {"and", "or", "in", "for", "of", "the"} and formatted:
            formatted.append(lower)
        else:
            formatted.append(word.capitalize())
    return " ".join(formatted)


def clean_text(raw_text: str) -> str:
    text = raw_text.replace("\r\n", "\n").replace("\r", "\n")
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def extract_topic_title(cleaned_text: str, file_path: Path) -> str:
    for line in cleaned_text.splitlines():
        stripped = line.strip()
        if stripped.startswith("# "):
            heading = stripped[2:].strip()
            if heading:
                return heading
    return format_topic_from_filename(file_path.stem)


def chunk_text(text: str, chunk_size: int = 550, overlap: int = 100) -> list[str]:
    if chunk_size <= 0:
        raise ValueError("chunk_size must be positive")
    if overlap < 0 or overlap >= chunk_size:
        raise ValueError("overlap must be >= 0 and < chunk_size")

    cleaned = clean_text(text)
    if not cleaned:
        return []

    if len(cleaned) <= chunk_size:
        return [cleaned]

    chunks: list[str] = []
    start = 0
    text_len = len(cleaned)

    while start < text_len:
        end = min(start + chunk_size, text_len)
        if end < text_len:
            # Prefer breaking on a paragraph or sentence boundary inside the latter half of the window.
            search_from = start + max(chunk_size // 2, 1)
            paragraph_break = cleaned.rfind("\n\n", search_from, end)
            newline_break = cleaned.rfind("\n", search_from, end)
            sentence_break = cleaned.rfind(". ", search_from, end)
            space_break = cleaned.rfind(" ", search_from, end)

            if paragraph_break != -1:
                end = paragraph_break
            elif newline_break != -1:
                end = newline_break
            elif sentence_break != -1:
                end = sentence_break + 1
            elif space_break != -1:
                end = space_break

        chunk = cleaned[start:end].strip()
        if chunk:
            chunks.append(chunk)

        if end >= text_len:
            break

        next_start = max(start + 1, end - overlap)
        start = next_start

    return chunks


def load_documents(knowledge_base_dir: Path) -> list[dict[str, str]]:
    if not knowledge_base_dir.exists():
        return []

    files = sorted(
        path
        for path in knowledge_base_dir.rglob("*")
        if path.is_file() and path.suffix.lower() in SUPPORTED_EXTENSIONS
    )

    documents: list[dict[str, str]] = []
    for file_path in files:
        raw_content = file_path.read_text(encoding="utf-8")
        cleaned = clean_text(raw_content)
        if not cleaned:
            continue

        rel_path = file_path.relative_to(knowledge_base_dir).as_posix()
        parts = rel_path.split("/")
        raw_category = parts[0] if len(parts) > 1 else "general"
        category = format_category(raw_category)
        topic = extract_topic_title(cleaned, file_path)
        source = f"{category} / {topic}"

        documents.append(
            {
                "document": rel_path,
                "category": category,
                "topic": topic,
                "source": source,
                "content": cleaned,
            }
        )

    return documents


def build_knowledge_chunks(
    knowledge_base_dir: Path,
    chunk_size: int = 550,
    overlap: int = 100,
) -> tuple[int, list[dict[str, Any]]]:
    documents = load_documents(knowledge_base_dir)
    chunks: list[dict[str, Any]] = []

    for doc in documents:
        doc_chunks = chunk_text(doc["content"], chunk_size=chunk_size, overlap=overlap)
        for idx, text in enumerate(doc_chunks):
            chunks.append(
                {
                    "text": text,
                    "document": doc["document"],
                    "category": doc["category"],
                    "topic": doc["topic"],
                    "source": doc["source"],
                    "chunk_index": idx,
                }
            )

    return len(documents), chunks
