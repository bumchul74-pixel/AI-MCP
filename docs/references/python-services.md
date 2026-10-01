# 외부 Python 서비스 실행

Python RAG, OCR과 PPT 생성 구현은 AI-MCP 저장소가 소유한다. AI-AGENT는 아래 네트워크 계약에만 의존한다.

| 서비스 | AI-MCP 소스 위치 | 기본 endpoint |
| --- | --- | --- |
| RAG REST | `rag-server` | `http://localhost:8000` |
| EasyOCR MCP | `rag-server/app/ocr` | `http://localhost:8001/ocr` |
| PPT MCP | `rag-server/app/ppt` (runtime: `.venv-ppt`) | `http://localhost:8002/ppt` |
| Playwright MCP | `rag-server/playwright-mcp` | `http://localhost:8003/pwm` |

`DOWNSTREAM_MCP_ENABLED=true`로 AI-MCP downstream client를 활성화하면 Playwright의
browser Tool catalog를 공통 `http://localhost:8092/mcp` endpoint에서 재노출한다.

로컬에서는 AI-MCP 저장소에서 각 시작 스크립트를 실행한다. AI-AGENT의 연결 주소는 환경변수 `RAG_SERVER_BASE_URL`, `EASYOCR_MCP_BASE_URL`, `PPT_MCP_URL`로 구성하고 실제 credential을 저장소에 기록하지 않는다.

Python 단위 테스트와 의존성 설치도 AI-MCP에서 수행한다. AI-AGENT의 `verifyAll`은 외부 Python 구현을 직접 실행하지 않는다.

EasyOCR PDF 처리 시 텍스트 레이어가 있으면 원문을 우선 사용한다. 단, 페이지 텍스트가 요청의 남은 `max_characters` 또는 `EASYOCR_MAX_NATIVE_TEXT_CHARACTERS_PER_PAGE`(기본 25,000자)를 넘거나 동일한 줄의 중복 비율이 45% 이상이면 숨김 OCR 레이어 팽창으로 판단해 해당 페이지만 이미지 EasyOCR로 다시 처리한다. 이미지 PDF와 fallback 페이지는 `EASYOCR_PDF_RENDER_SCALE` 배율로 렌더링하며 기본값은 4, 허용 범위는 2~6이다. fallback 이후에도 문서 전체가 요청 제한을 넘으면 내용을 자르지 않고 tool error로 반환한다.
