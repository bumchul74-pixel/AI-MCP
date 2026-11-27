import tomllib
import unittest
from pathlib import Path


RAG_SERVER = Path(__file__).resolve().parents[1]


class DoclingMcpConfigTest(unittest.TestCase):
    def test_isolated_project_pins_local_docling_runtime(self):
        project_file = RAG_SERVER / "docling-mcp" / "pyproject.toml"
        with project_file.open("rb") as stream:
            project = tomllib.load(stream)

        self.assertEqual(project["project"]["requires-python"], ">=3.10")
        self.assertIn("docling-mcp[local]==3.5.0", project["project"]["dependencies"])
        self.assertEqual(
            project["project"]["scripts"]["ai-mcp-docling-server"],
            "ai_mcp_docling_runtime.server:main",
        )

    def test_start_scripts_expose_streamable_http_on_dedicated_port(self):
        docling_script = (RAG_SERVER / "start-docling-server.ps1").read_text(encoding="utf-8")
        all_script = (RAG_SERVER / "start-all-servers.ps1").read_text(encoding="utf-8")

        self.assertIn('Join-Path $ScriptDir "docling-mcp"', docling_script)
        self.assertIn("--endpoint $Endpoint", docling_script)
        self.assertIn("[int]$Port = 8004", docling_script)
        self.assertIn('[string]$Endpoint = "/dcg"', docling_script)
        self.assertIn("-not $SkipInstall -or $NeedsBootstrap", docling_script)
        self.assertIn('-ScriptName "start-docling-server.ps1"', all_script)
        self.assertIn('[int]$DoclingPort = 8004', all_script)
        self.assertIn('[string]$DoclingEndpoint = "/dcg"', all_script)
        self.assertIn('$DoclingPort$DoclingEndpoint', all_script)
        self.assertIn('[int]$ReadyTimeoutSeconds = 1200', all_script)


if __name__ == "__main__":
    unittest.main()
