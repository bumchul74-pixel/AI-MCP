"""Check PDF text detection against real PDFium extraction."""

from pathlib import Path
from tempfile import TemporaryDirectory

from ai_mcp_docling_runtime.auto_conversion import _needs_ocr


def _pdf(path: Path, text: str) -> None:
    content = f"BT /F1 12 Tf 40 700 Td ({text}) Tj ET".encode("ascii") if text else b""
    objects = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>",
        b"<< /Length " + str(len(content)).encode() + b" >>\nstream\n" + content + b"\nendstream",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
    ]
    output = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for index, body in enumerate(objects, 1):
        offsets.append(len(output))
        output.extend(f"{index} 0 obj\n".encode() + body + b"\nendobj\n")
    xref = len(output)
    output.extend(f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode())
    for offset in offsets[1:]:
        output.extend(f"{offset:010d} 00000 n \n".encode())
    output.extend(f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode())
    path.write_bytes(output)


def test_selects_ocr_only_without_extractable_text() -> None:
    with TemporaryDirectory() as directory:
        text_pdf = Path(directory) / "text.pdf"
        scanned_pdf = Path(directory) / "scanned.pdf"
        _pdf(text_pdf, "Shipbuilding specification page 1")
        _pdf(scanned_pdf, "")
        assert _needs_ocr(text_pdf) is False
        assert _needs_ocr(scanned_pdf) is True
