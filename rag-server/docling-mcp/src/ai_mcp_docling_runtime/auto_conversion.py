"""Select OCR per local PDF while keeping Docling's conversion/export contract."""

from __future__ import annotations

from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path
from typing import cast

from docling.datamodel.base_models import InputFormat
from docling.datamodel.pipeline_options import OcrOptions, PdfPipelineOptions, PictureDescriptionVlmEngineOptions
from docling.document_converter import DocumentConverter, PdfFormatOption
from docling.models.factories import get_ocr_factory
from docling_mcp.docling_cache import get_cache_key, local_conversion_context
from docling_mcp.logger import setup_logger
from docling_mcp.settings.service_client import ConversionMode, settings
from docling_mcp.shared import local_document_cache, mcp
from docling_mcp.tools import conversion as default_conversion
from docling_mcp.tools.converters.base import ConversionOutput
from docling_mcp.tools.converters.local import LocalDocumentConverter
from docling_mcp.tools.converters.sources import fetched_source
from mcp.types import ToolAnnotations
import pypdfium2 as pdfium


logger = setup_logger()


@dataclass
class AutoConversionOutput:
    from_cache: bool
    document_key: str
    ocr_used: bool


def _needs_ocr(source: Path) -> bool:
    with pdfium.PdfDocument(str(source)) as pdf:
        if len(pdf) < 1 or len(pdf) > 100:
            raise ValueError("PDF must contain between 1 and 100 pages")
        for index in range(len(pdf)):
            page = pdf[index]
            try:
                text_page = page.get_textpage()
                try:
                    if len(text_page.get_text_range().strip()) < 20:
                        return True
                finally:
                    text_page.close()
            finally:
                page.close()
    return False


class _ModeConverter(LocalDocumentConverter):
    def __init__(self, do_ocr: bool, capture_pictures: bool = False) -> None:
        super().__init__()
        self._do_ocr = do_ocr
        self._capture_pictures = capture_pictures

    def _get_converter(self) -> DocumentConverter:
        if self._converter is not None:
            return self._converter
        options = PdfPipelineOptions()
        options.generate_page_images = settings.keep_images or self._capture_pictures
        options.generate_picture_images = self._capture_pictures
        options.images_scale = settings.images_scale
        options.do_ocr = self._do_ocr
        if self._do_ocr:
            kwargs = {"lang": settings.ocr_lang} if settings.ocr_lang else {}
            options.ocr_options = cast(
                OcrOptions, get_ocr_factory().create_options(kind=settings.ocr_engine, **kwargs)
            )
        options.do_table_structure = settings.do_table_structure
        options.do_picture_description = settings.do_picture_description
        if settings.do_picture_description and settings.picture_description_preset:
            options.picture_description_options = PictureDescriptionVlmEngineOptions.from_preset(
                settings.picture_description_preset
            )
        self._converter = DocumentConverter(
            format_options={
                InputFormat.PDF: PdfFormatOption(pipeline_options=options),
                InputFormat.IMAGE: PdfFormatOption(pipeline_options=options),
            }
        )
        return self._converter

    def convert_document(self, source: str) -> ConversionOutput:
        source = source.strip("\"'")
        context = local_conversion_context()
        context["options"]["do_ocr"] = self._do_ocr
        context["options"]["capture_pictures"] = self._capture_pictures
        context["auto_ocr_version"] = 1
        key = get_cache_key(source, conversion=context)
        if key in local_document_cache:
            return ConversionOutput(True, key)
        with fetched_source(source) as local_source:
            return self._convert_local_source(source, local_source, key)


@lru_cache(maxsize=4)
def _converter(do_ocr: bool, capture_pictures: bool = False) -> _ModeConverter:
    return _ModeConverter(do_ocr, capture_pictures)


def install_auto_pdf_tool() -> None:
    original = default_conversion.convert_document_into_docling_document
    mcp.remove_tool("convert_document_into_docling_document")

    @mcp.tool(
        name="convert_document_into_docling_document",
        title="Convert document into Docling document with automatic PDF OCR",
        structured_output=True,
        annotations=ToolAnnotations(readOnlyHint=False, destructiveHint=False),
    )
    def convert_document_into_docling_document(source: str, capture_pictures: bool = False) -> AutoConversionOutput:
        path = Path(source.strip("\"'"))
        if settings.conversion_mode != ConversionMode.LOCAL or not path.is_file() or path.suffix.lower() != ".pdf":
            result = original(source)
            return AutoConversionOutput(result.from_cache, result.document_key, settings.do_ocr)
        do_ocr = _needs_ocr(path)
        logger.info(f"Automatic PDF OCR selected: {do_ocr}")
        result = _converter(do_ocr, capture_pictures).convert_document(source)
        default_conversion.cleanup_memory()
        return AutoConversionOutput(result.from_cache, result.document_key, do_ocr)
