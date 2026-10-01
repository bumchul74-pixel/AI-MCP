# PDF 표 숫자 OCR 정확도 개선

## 목표

견적서 표의 단가, Core수, 서버수와 공급금액을 숫자 그대로 추출한다.

## 구현

1. PDF 텍스트 레이어가 충분하면 PyMuPDF 원문을 우선 사용한다.
2. 텍스트 레이어가 없으면 EasyOCR용 PDF 렌더링 배율을 기본 4배로 높인다.
3. 사용한 추출 방식을 page와 응답 metadata에 기록한다.
4. 단위 테스트와 Python 서비스 테스트를 실행한다.

## 제약

- 손상된 OCR 숫자를 추측해서 보정하지 않는다.
- PDF 페이지·파일 크기 제한을 유지한다.
- 렌더링 배율은 2~6 범위로 제한한다.

## Rollback

native text 우선 분기를 제거하고 기본 렌더링 배율을 2로 되돌린다.

## 완료 결과

- PDF 텍스트 레이어가 충분하면 `pdf_text` 방식으로 원문 숫자를 직접 추출한다.
- 이미지 PDF는 기본 4배 렌더링 후 `easyocr` 방식으로 추출한다.
- 각 page와 최상위 응답에 사용한 추출 방식 metadata를 제공한다.
- `EASYOCR_PDF_RENDER_SCALE`은 2~6 범위로 제한한다.

## 검증 증거

- EasyOCR MCP 단위 테스트 6건: 성공
- `gradlew clean test`: 성공
- `gradlew ragTest`: EasyOCR를 포함한 18건은 통과했으나 별도 PPT 테스트 import가 `.venv`의 python-pptx 부재로 실패했다.

## 운영 반영

- 실행 중인 EasyOCR MCP를 재시작해야 새 코드가 적용된다.
- AI-AGENT는 동일 SHA PDF를 중복 반환하고 재매핑은 저장 OCR을 사용하므로, 기존 견적서를 삭제한 뒤 PDF를 다시 업로드해야 새 OCR 결과를 확인할 수 있다.
