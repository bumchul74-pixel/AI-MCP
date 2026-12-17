"""Picture export keeps Docling's figure crops separate from Markdown."""

import base64
from io import BytesIO
from types import SimpleNamespace
import unittest
from unittest.mock import patch

from PIL import Image

from ai_mcp_docling_runtime import picture_export


class Picture:
    def __init__(self):
        self.prov = [SimpleNamespace(page_no=1, bbox=SimpleNamespace(model_dump=lambda **_: {
            "l": 10.0, "t": 20.0, "r": 40.0, "b": 60.0, "coord_origin": "TOPLEFT",
        }))]

    def get_image(self, document):
        return Image.new("RGB", (80, 50), "white")


class PictureExportTest(unittest.TestCase):
    def test_lists_and_exports_one_picture(self):
        with patch.object(picture_export, "local_document_cache", {"key": SimpleNamespace(pictures=[Picture()])}):
            listed = picture_export.list_pictures("key")
            exported = picture_export.export_picture("key", 0)

        self.assertEqual(len(listed.pictures), 1)
        self.assertFalse(listed.truncated)
        self.assertEqual(listed.pictures[0].bbox["l"], 10.0)
        self.assertEqual((exported.media_type, exported.page_no), ("image/png", 1))
        with Image.open(BytesIO(base64.b64decode(exported.data_base64))) as image:
            self.assertEqual(image.size, (80, 50))

    def test_rejects_missing_document_and_invalid_index(self):
        with patch.object(picture_export, "local_document_cache", {"key": SimpleNamespace(pictures=[Picture()])}):
            with self.assertRaisesRegex(ValueError, "unavailable"):
                picture_export.list_pictures("missing")
            with self.assertRaisesRegex(ValueError, "out of range"):
                picture_export.export_picture("key", 1)
