from __future__ import annotations
import hashlib
import os
from pathlib import Path
from app.vector_store import LocalVectorStore

class WikiIndex:
    def __init__(self, store: LocalVectorStore) -> None:
        self.store = store
        self.root = Path(os.getenv("AI_WORKFLOW_WIKI_ROOT", str(Path(__file__).resolve().parents[2].parent / "AI-WORKFLOW"))).resolve()
        self.revisions: dict[str, str] = {}

    def sync(self) -> None:
        paths = list((self.root / "docs/product-specs/screens").glob("*.md"))
        paths += [self.root / name for name in (
            "ARCHITECTURE.md", "docs/RELIABILITY.md", "docs/SECURITY.md",
            "docs/references/ui-style-standard.md", "docs/references/java-hexagonal-policy.md",
            "docs/product-specs/ui-architecture.md", "docs/product-specs/backend-architecture.md",
            "docs/product-specs/database-physical-model.md")]
        current = set()
        for path in paths:
            if not path.is_file() or path.stat().st_size > 1024 * 1024:
                continue
            source = "wiki:" + path.relative_to(self.root).as_posix()
            current.add(source)
            content = path.read_text(encoding="utf-8")
            revision = hashlib.sha256(content.encode("utf-8")).hexdigest()
            if self.revisions.get(source) == revision:
                continue
            self.store.delete_source(source)
            self.store.add_document(source, content, 1200, 150,
                                    file_path=source[5:], file_hash=revision,
                                    metadata={"kind": "wiki"})
            self.revisions[source] = revision
        for source in set(self.revisions) - current:
            self.store.delete_source(source)
            del self.revisions[source]

    def search(self, question: str, limit: int) -> list[dict]:
        self.sync()
        # The shared store contains other documents; rank only WIKI chunks.
        from app.vector_store import cosine_similarity, embed_text, search_result_payload
        query = embed_text(question)
        with self.store._lock:
            chunks = [item for item in self.store.chunks if item.source_key.startswith("wiki:")]
        def relevance(item):
            score = cosine_similarity(query, item.embedding)
            if "온톨로지" in question and "ontology" in item.source_key:
                score += 0.25
            if "테이블" in question and "database-physical-model" in item.source_key and ("ontology" in item.content.lower() or "온톨로지" in item.content):
                score += 0.45
            return score
        ranked = sorted(((relevance(item), item) for item in chunks),
                        key=lambda pair: pair[0], reverse=True)
        results = []
        counts = {}
        for score, item in ranked:
            if score <= 0 or len(results) >= limit:
                break
            if counts.get(item.source_key, 0) >= 2:
                continue
            counts[item.source_key] = counts.get(item.source_key, 0) + 1
            results.append(search_result_payload(item, score))
        return results


