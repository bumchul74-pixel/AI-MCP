"""Run Docling MCP on the repository's configured Streamable HTTP path."""

from __future__ import annotations

import argparse

from docling_mcp.logger import setup_logger
from docling_mcp.shared import mcp


def _endpoint(value: str) -> str:
    endpoint = value.strip()
    if not endpoint:
        raise argparse.ArgumentTypeError("endpoint must not be empty")
    return endpoint if endpoint.startswith("/") else f"/{endpoint}"


def _load_default_features() -> None:
    logger = setup_logger()
    logger.info("loading conversion tools...")
    import docling_mcp.tools.conversion  # noqa: F401

    logger.info("loading generation tools...")
    import docling_mcp.tools.generation  # noqa: F401

    logger.info("loading manipulation tools...")
    import docling_mcp.tools.manipulation  # noqa: F401

    logger.info("loading prompts...")
    import docling_mcp.prompts.conversion  # noqa: F401
    import docling_mcp.prompts.generation  # noqa: F401
    import docling_mcp.prompts.manipulation  # noqa: F401

    from ai_mcp_docling_runtime.auto_conversion import install_auto_pdf_tool
    install_auto_pdf_tool()
    from ai_mcp_docling_runtime.picture_export import install_picture_tools
    install_picture_tools()
    from ai_mcp_docling_runtime.layout_export import install_layout_export_tool
    install_layout_export_tool()


def main() -> None:
    parser = argparse.ArgumentParser(description="Run the AI-MCP Docling service")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8004)
    parser.add_argument("--endpoint", type=_endpoint, default="/dcg")
    parser.add_argument("--json-response", action="store_true")
    args = parser.parse_args()

    _load_default_features()
    mcp.run(
        transport="streamable-http",
        host=args.host,
        port=args.port,
        streamable_http_path=args.endpoint,
        json_response=args.json_response,
    )


if __name__ == "__main__":
    main()
