from __future__ import annotations

import base64
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from app.ocr.easyocr_server import (
    _decode_base64_document,
    _decode_base64_image,
    _document_text_limit,
    _native_text_rejection_reason,
    _normalize_results,
    _native_pdf_page,
    _pdf_render_scale,
    _read_pdf,
    _resolve_image_path,
)


class EasyOcrMcpTest(unittest.TestCase):
    def test_uses_native_pdf_text_when_text_layer_is_available(self) -> None:
        class TextPage:
            def get_text(self, mode: str, sort: bool = False):
                if mode == "text":
                    return "견적서 상세내역 " + "단가 500,000 Core수 4 서버수 2 공급금액 2,000,000 " * 3
                return [(10, 20, 80, 40, "500,000", 0, 0, 0)]

        result = _native_pdf_page(TextPage())

        self.assertIsNotNone(result)
        self.assertEqual("pdf_text", result["extraction_method"])
        self.assertIn("500,000", result["text"])
        self.assertEqual("500,000", result["regions"][0]["text"])

    def test_pdf_render_scale_defaults_to_four_and_is_bounded(self) -> None:
        with patch.dict(os.environ, {}, clear=False):
            os.environ.pop("EASYOCR_PDF_RENDER_SCALE", None)
            self.assertEqual(4.0, _pdf_render_scale())
        with patch.dict(os.environ, {"EASYOCR_PDF_RENDER_SCALE": "20"}):
            self.assertEqual(6.0, _pdf_render_scale())
        with patch.dict(os.environ, {"EASYOCR_PDF_RENDER_SCALE": "1"}):
            self.assertEqual(2.0, _pdf_render_scale())

    def test_normalizes_easyocr_regions(self) -> None:
        result = _normalize_results([
            ([[0, 0], [10, 0], [10, 5], [0, 5]], "안녕하세요", 0.97),
            ([[0, 6], [10, 6], [10, 11], [0, 11]], "EasyOCR", 0.91),
        ])

        self.assertEqual(chr(10).join(["안녕하세요", "EasyOCR"]), result["text"])
        self.assertEqual(2, result["region_count"])
        self.assertEqual(0.97, result["regions"][0]["confidence"])
        self.assertEqual(["ko", "en"], result["languages"])

    def test_rejects_oversized_or_repeated_native_pdf_text(self) -> None:
        self.assertEqual(
            "native_text_length",
            _native_text_rejection_reason("가" * 25_001, 25_000),
        )
        repeated = "\n".join(["공급금액 1,000,000원"] * 150)
        self.assertEqual(
            "native_text_repetition",
            _native_text_rejection_reason(repeated, 25_000),
        )
        unique = "\n".join(f"품목 {index} 공급금액 {index * 1000}원" for index in range(150))
        self.assertIsNone(_native_text_rejection_reason(unique, 25_000))

    def test_bounds_document_text_limit(self) -> None:
        self.assertEqual(200_000, _document_text_limit(200_000))
        self.assertEqual(10_000, _document_text_limit(1))
        self.assertEqual(1_000_000, _document_text_limit(2_000_000))

    def test_pdf_reprocesses_repeated_native_text_as_image_ocr(self) -> None:
        class Pixmap:
            def tobytes(self, image_type: str) -> bytes:
                self.assert_image_type = image_type
                return b"rendered-page"

        class Page:
            def get_text(self, mode: str, sort: bool = False):
                if mode == "text":
                    return "\n".join(["공급금액 1,000,000원"] * 150)
                return [(10, 20, 80, 40, "1,000,000", 0, 0, 0)]

            def get_pixmap(self, matrix, alpha: bool):
                return Pixmap()

        class Pdf:
            page_count = 1

            def __enter__(self):
                return self

            def __exit__(self, *args):
                return False

            def __iter__(self):
                return iter([Page()])

        image_result = {
            "text": "공급금액 1,000,000원",
            "regions": [],
            "region_count": 0,
            "languages": ["ko", "en"],
        }
        with patch("fitz.open", return_value=Pdf()), patch(
                "app.ocr.easyocr_server._read_image", return_value=image_result):
            result = _read_pdf(b"pdf", 10, 200_000)

        self.assertEqual("공급금액 1,000,000원", result["pages"][0]["text"])
        self.assertEqual("easyocr", result["pages"][0]["extraction_method"])
        self.assertEqual(
            "native_text_repetition",
            result["pages"][0]["native_text_fallback_reason"],
        )

    def test_decodes_image_data_url(self) -> None:
        raw_image = b"image-bytes"
        encoded = base64.b64encode(raw_image).decode("ascii")

        self.assertEqual(
            raw_image,
            _decode_base64_image(f"data:image/png;base64,{encoded}"),
        )

    def test_decodes_pdf_data_url(self) -> None:
        raw_pdf = b"%PDF-1.7 sample"
        encoded = base64.b64encode(raw_pdf).decode("ascii")

        self.assertEqual(
            raw_pdf,
            _decode_base64_document(f"data:application/pdf;base64,{encoded}"),
        )
    def test_file_access_is_restricted_to_configured_directories(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            allowed_directory = Path(directory).resolve()
            image = allowed_directory / "sample.png"
            image.write_bytes(b"png")

            with patch.dict(os.environ, {"EASYOCR_ALLOWED_DIRS": str(allowed_directory)}):
                self.assertEqual(image, _resolve_image_path(str(image)))

            outside = allowed_directory.parent / "outside.png"
            with patch.dict(os.environ, {"EASYOCR_ALLOWED_DIRS": str(allowed_directory)}):
                with self.assertRaisesRegex(ValueError, "outside"):
                    _resolve_image_path(str(outside))


if __name__ == "__main__":
    unittest.main()
