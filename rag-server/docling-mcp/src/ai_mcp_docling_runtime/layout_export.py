"""Repair detached Docling Markdown values using source PDF text coordinates."""

from __future__ import annotations

import re
from dataclasses import dataclass

from docling_mcp.shared import local_document_cache, mcp
from docling_mcp.tools.generation import export_docling_document_to_markdown
from mcp.types import ToolAnnotations


@dataclass
class LayoutMarkdown:
    document_key: str
    markdown: str


def _normalized(value: str) -> str:
    return re.sub(r"\s+", " ", value.strip())


def _box(item):
    if not item.prov or "\n" in item.text or "\r" in item.text:
        return None
    return item.prov[0].bbox


def _same_pdf_line(left, right) -> bool:
    if left.prov[0].page_no != right.prov[0].page_no:
        return False
    a, b = _box(left), _box(right)
    if a is None or b is None or a.coord_origin != b.coord_origin or b.l <= a.r + 2:
        return False
    a_height, b_height = abs(a.t - a.b), abs(b.t - b.b)
    a_center, b_center = (a.t + a.b) / 2, (b.t + b.b) / 2
    return abs(a_center - b_center) <= max(3.0, min(a_height, b_height) * 0.35)


def _label_candidate(item) -> bool:
    text = item.text.strip()
    if not text or re.search(r"\s:\s*\S", text):
        return False
    if text.startswith("- ") or re.match(r"\d+(?:\.\d+)+\s", text):
        return True
    # Unnumbered dimension labels are common in scanned specification tables.
    return (len(text) <= 80 and len(text.split()) <= 8
            and re.fullmatch(r"[\w\s()./%+-]+", text) is not None)


def align_markdown_to_pdf_rows(markdown: str, items: list) -> str:
    """Join only unique label/value fragments that occupy one physical PDF line."""
    lines = markdown.split("\n")
    positions: dict[str, list[int]] = {}
    for index, line in enumerate(lines):
        positions.setdefault(_normalized(line), []).append(index)
    labels = [item for item in items if _box(item) is not None and _label_candidate(item)]
    values = [item for item in items if _box(item) is not None
              and item.text.lstrip().startswith(":") and len(item.text.strip()) > 1]
    changes: dict[int, tuple[set[int], str]] = {}
    used_labels: set[int] = set()
    for value in values:
        candidates = [(index, label) for index, label in enumerate(labels)
                      if index not in used_labels and _same_pdf_line(label, value)]
        if len(candidates) != 1:
            continue
        label_index, label = candidates[0]
        if sum(_same_pdf_line(label, candidate) for candidate in values) != 1:
            continue
        label_positions = positions.get(_normalized(label.text), [])
        value_positions = positions.get(_normalized(value.text), [])
        if len(label_positions) != 1 or len(value_positions) != 1:
            continue
        start, end = label_positions[0], value_positions[0]
        if start >= end or end - start > 50 or start in changes:
            continue
        middle: list[tuple[float, int, str]] = []
        for item in items:
            box = _box(item)
            if box is None or item is label or item is value:
                continue
            if not _same_pdf_line(label, item) or not _same_pdf_line(item, value):
                continue
            matches = positions.get(_normalized(item.text), [])
            if len(matches) == 1 and start < matches[0] < end:
                middle.append((box.l, matches[0], lines[matches[0]].strip()))
        middle.sort()
        removed = {end, *(position for _, position, _ in middle)}
        joined = " ".join([text for _, _, text in middle] + [lines[end].strip()])
        changes[start] = (removed, joined)
        used_labels.add(label_index)
    if not changes:
        return markdown
    removed = set().union(*(indexes for indexes, _ in changes.values()))
    if len(removed) != sum(len(indexes) for indexes, _ in changes.values()):
        return markdown
    result = [line.rstrip() + " " + changes[index][1] if index in changes else line
              for index, line in enumerate(lines) if index not in removed]
    return re.sub(r"\n{3,}", "\n\n", "\n".join(result))


def install_layout_export_tool() -> None:
    @mcp.tool(
        name="export_docling_document_to_layout_markdown",
        title="Export Markdown with values aligned to source PDF rows",
        structured_output=True,
        annotations=ToolAnnotations(readOnlyHint=True, destructiveHint=False),
    )
    def export_docling_document_to_layout_markdown(
        document_key: str, max_size: int | None = None
    ) -> LayoutMarkdown:
        """Use cached PDF text coordinates to pair detached label/value fragments."""
        if max_size is not None and (max_size < 1 or max_size > 262_144):
            raise ValueError("Markdown size limit is out of range")
        output = export_docling_document_to_markdown(document_key, max_size=max_size)
        document = local_document_cache[document_key]
        repaired = align_markdown_to_pdf_rows(output.markdown, document.texts)
        if max_size is not None and len(repaired) > max_size:
            repaired = repaired[:max_size]
        return LayoutMarkdown(document_key, repaired)
