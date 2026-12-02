# 셰이더 가이드

모든 셰이더는 `assets/mineofduty/shaders/`에 있고 GLSL 150 core(OpenGL 3.2)로 작성합니다.

## 전처리 (`engine/shader/ShaderPreprocessor`)

- `#include "common/xxx.glsl"` — 프로그램당 한 번만 포함, 순환 포함은 오류
- 정의(define)는 `#version` 바로 뒤에 주입 (예: `TERRAIN`, `FOLIAGE`, `DEPTH_ONLY`, `SHADOW`)
- `#line` 지시문으로 파일 번호를 기록해, 컴파일 오류 로그를 원래 파일:줄로 바꿔 보여 줌(`annotateLog`)
- 개발 중 `/reloadshaders` 명령 또는 설정 → 개발자 → "셰이더 다시 불러오기"로 재컴파일. 실패하면 이전 프로그램을 유지

## 유니폼 블록

| 바인딩 | 블록 | 내용 |
|---|---|---|
| 0 | Frame | 카메라 행렬, 시간, 태양, 안개, 날씨 젖음 |
| 1 | Lights | 점광원 |
| 2 | Materials | 머티리얼 파라미터 (`materials/materials.json`) |
| 3 | Shadows | 캐스케이드 행렬 3단계 |

## 렌더 순서 (`engine/renderer/WorldRenderer`)

깊이 프리패스 → 깊이 복사 → SSAO(+블러) → CSM 그림자 3단계 → 라이팅 MRT(색 RGBA16F, 노멀+거칠기, 기타) → 하늘 → 물(굴절용 씬 복사) → SSR → 안개/볼류메트릭 → 파티클·비 → 블룸 다운/업 → 자동 노출 → 톤매핑(ACES)·색 보정·색각 보정 → FXAA 업스케일 → UI

## 인스턴스 파라미터

`RenderObject`마다 머티리얼, 변형값(또는 16 이상이면 RGB565 색조로 해석), 발광, 날씨 노출(비에 젖는 정도)을 넘깁니다.
`world/standard.frag`가 젖은 표면·웅덩이·이끼/감염 덮개를 처리합니다.

## 품질 설정

그림자·반사·안개·식생·파티클·텍스처 품질, 렌더 배율, SSAO/SSR/볼류메트릭/블룸/필름 그레인 등은 `RenderSettings`로 모이고, 안전 모드는 고급 효과를 모두 끈 최소 경로를 씁니다.
