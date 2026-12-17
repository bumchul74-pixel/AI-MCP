import unittest
from types import SimpleNamespace

from ai_mcp_docling_runtime.layout_export import align_markdown_to_pdf_rows


def fragment(text, left, right, center, page=1):
    bbox = SimpleNamespace(l=left, r=right, t=center + 5, b=center - 5,
                           coord_origin="BOTTOMLEFT")
    return SimpleNamespace(text=text, prov=[SimpleNamespace(page_no=page, bbox=bbox)])


class LayoutExportTest(unittest.TestCase):
    def test_joins_unique_unnumbered_dimension_labels_on_same_row(self):
        raw = "Length p.p.\n\n:45.0m\n\nDepth\n\n: 3.5m\n"
        items = [fragment("Length p.p.", 90, 180, 610),
                 fragment(":45.0m", 260, 330, 610),
                 fragment("Depth", 90, 150, 590),
                 fragment(": 3.5m", 260, 330, 590)]

        result = align_markdown_to_pdf_rows(raw, items)

        self.assertIn("Length p.p. :45.0m", result)
        self.assertIn("Depth : 3.5m", result)
        self.assertEqual(result, align_markdown_to_pdf_rows(result, items))

    def test_preserves_plain_label_with_multiple_values_on_same_row(self):
        raw = "Length p.p.\n\n:45.0m\n\n:47.0m\n"
        items = [fragment("Length p.p.", 90, 180, 610),
                 fragment(":45.0m", 260, 330, 610),
                 fragment(":47.0m", 350, 420, 610)]
        self.assertEqual(raw, align_markdown_to_pdf_rows(raw, items))

    def test_joins_only_values_on_the_same_pdf_rows(self):
        raw = ("- 전 장 (Length O.A)\n- 수선간장 (Length B.P)\n\n"
               ": 약 12.450 M\n\n: 10.000 M\n")
        items = [
            fragment("- 전 장 (Length O.A)", 80, 240, 624),
            fragment("- 수선간장 (Length B.P)", 80, 240, 605),
            fragment(": 약 12.450 M", 356, 456, 624),
            fragment(": 10.000 M", 356, 456, 605),
        ]

        result = align_markdown_to_pdf_rows(raw, items)

        self.assertIn("- 전 장 (Length O.A) : 약 12.450 M", result)
        self.assertIn("- 수선간장 (Length B.P) : 10.000 M", result)
        self.assertNotIn("\n: 약 12.450 M", result)
        self.assertEqual(result, align_markdown_to_pdf_rows(result, items))

    def test_joins_middle_fragment_on_the_same_pdf_row(self):
        raw = "- 폭 (형)\n\n(Breadth, MLD.)\n\n: 2.800 M\n"
        items = [fragment("- 폭 (형)", 80, 160, 580),
                 fragment("(Breadth, MLD.)", 170, 250, 580),
                 fragment(": 2.800 M", 356, 456, 580)]
        self.assertIn("- 폭 (형) (Breadth, MLD.) : 2.800 M",
                      align_markdown_to_pdf_rows(raw, items))

    def test_preserves_ambiguous_or_different_page_fragments(self):
        raw = "- 길이\n- 길이\n\n: 10.000 M\n"
        items = [fragment("- 길이", 80, 140, 600),
                 fragment(": 10.000 M", 356, 456, 600)]
        self.assertEqual(raw, align_markdown_to_pdf_rows(raw, items))
        raw = "- 길이\n\n: 10.000 M\n"
        items[1] = fragment(": 10.000 M", 356, 456, 600, page=2)
        self.assertEqual(raw, align_markdown_to_pdf_rows(raw, items))


if __name__ == "__main__":
    unittest.main()
