"""Bounded, read-only picture export from cached Docling documents."""

from __future__ import annotations

import base64
from dataclasses import dataclass
from io import BytesIO

from docling_mcp.shared import local_document_cache, mcp
from mcp.types import ToolAnnotations


MAX_PICTURES = 20
MAX_BYTES = 4 * 1024 * 1024
MAX_EDGE = 2400


@dataclass
class PictureInfo:
    index: int
    page_no: int
    bbox: dict | None


@dataclass
class PictureList:
    pictures: list[PictureInfo]
    truncated: bool


@dataclass
class PictureData:
    index: int
    page_no: int
    bbox: dict | None
    media_type: str
    width: int
    height: int
    data_base64: str


def _document(document_key: str):
    if not document_key or len(document_key) > 128 or document_key not in local_document_cache:
        raise ValueError("Docling document is unavailable")
    return local_document_cache[document_key]


def _info(index: int, picture) -> PictureInfo:
    provenance = picture.prov[0] if picture.prov else None
    bbox = provenance.bbox.model_dump(mode="json") if provenance and provenance.bbox else None
    return PictureInfo(index, provenance.page_no if provenance else 1, bbox)


def list_pictures(document_key: str) -> PictureList:
    document = _document(document_key)
    return PictureList(
        [_info(index, picture) for index, picture in enumerate(document.pictures[:MAX_PICTURES])],
        len(document.pictures) > MAX_PICTURES,
    )


def export_picture(document_key: str, index: int) -> PictureData:
    document = _document(document_key)
    if index < 0 or index >= min(len(document.pictures), MAX_PICTURES):
        raise ValueError("Picture index is out of range")
    picture = document.pictures[index]
    image = picture.get_image(document)
    if image is None:
        raise ValueError("Picture image is unavailable")
    if image.width < 1 or image.height < 1 or image.width * image.height > 50_000_000:
        raise ValueError("Picture dimensions exceed the limit")
    image = image.copy()
    image.thumbnail((MAX_EDGE, MAX_EDGE))
    while True:
        output = BytesIO()
        image.save(output, format="PNG", optimize=True)
        if output.tell() <= MAX_BYTES:
            break
        if max(image.size) <= 600:
            raise ValueError("Picture exceeds the size limit")
        image.thumbnail((int(image.width * 0.75), int(image.height * 0.75)))
    info = _info(index, picture)
    return PictureData(
        index, info.page_no, info.bbox, "image/png", image.width, image.height,
        base64.b64encode(output.getvalue()).decode("ascii"),
    )


def install_picture_tools() -> None:
    @mcp.tool(
        name="list_docling_document_pictures",
        title="List detected pictures in a cached Docling document",
        structured_output=True,
        annotations=ToolAnnotations(readOnlyHint=True, destructiveHint=False),
    )
    def list_docling_document_pictures(document_key: str) -> PictureList:
        """List up to 20 picture indexes, source pages, and PDF bounding boxes."""
        return list_pictures(document_key)

    @mcp.tool(
        name="export_docling_document_picture",
        title="Export one detected Docling picture as bounded PNG",
        structured_output=True,
        annotations=ToolAnnotations(readOnlyHint=True, destructiveHint=False),
    )
    def export_docling_document_picture(document_key: str, index: int) -> PictureData:
        """Return one PNG with page and region metadata; reject missing or oversized pictures."""
        return export_picture(document_key, index)
