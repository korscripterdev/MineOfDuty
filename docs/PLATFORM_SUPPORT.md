# 지원 환경

| 항목 | 지원 |
|---|---|
| Minecraft | Java Edition 1.20.1 |
| 로더 | Fabric Loader 0.19.5 이상 (Fabric API 불필요) |
| Java | 17 (Minecraft 1.20.1 기본 런타임) |
| OpenGL | 3.2 Core 이상. `ARB_instanced_arrays`, `ARB_timer_query` 폴백 포함 |
| 운영체제 | Windows 10/11 x64, Linux x64/arm64 (X11·Wayland), macOS (Intel·Apple Silicon) |

## 검증 상태 (정직하게)

| 환경 | 컴파일·단위 테스트 | 실제 실행 |
|---|---|---|
| Windows 11 x64, NVIDIA GPU | 로컬에서 통과 | `runSelfTest` 통합 시나리오 통과, 스크린샷 확인 |
| Linux / macOS (x64, arm64) | GitHub Actions 워크플로 구성 | **실제 GPU 실행은 검증하지 않음** |

macOS는 OpenGL 4.1에서 멈춘 deprecated 드라이버를 쓰므로 3.2 Core 경로는 동작해야 하지만 확인되지 않았습니다.
Linux Wayland에서는 GLFW가 XWayland로 실행되는 것이 일반적입니다.

## 입력기(IME)

자체 두벌식 조합기를 기본으로 씁니다. OS 한글 입력기가 이미 완성 글자를 보내면 이를 감지해 내부 조합을 끄고 OS 입력을 그대로 받습니다(중복 입력 방지).
