# 아키텍처

## Minecraft 위에 올리는 방식

Mine of Duty는 마인크래프트의 창, OpenGL 컨텍스트, GLFW 입력, 오디오 장치만 빌려 쓰고 나머지는 모두 대체합니다.
Fabric API 없이 Mixin 7개로 연결합니다 (`mixin/`).

| Mixin | 역할 |
|---|---|
| `GameRendererMixin` | `GameRenderer.render`를 HEAD에서 취소하고 `GameEngine.frame()`을 호출. 로딩 오버레이 위에는 스플래시를 그림 |
| `MinecraftMixin` | `setScreen`을 빈 `HostScreen`으로 바꿔 바닐라 화면 차단, 창 제목, 프레임 제한, 종료 처리 |
| `KeyboardHandlerMixin`, `MouseHandlerMixin` | 키·문자·버튼·이동·휠을 `InputSink`(자체 `InputSystem`)로 전달 |
| `MusicManagerMixin` | 바닐라 음악 정지 |
| `AudioLibraryMixin` | 오디오 장치 생성/해제 시점을 `AudioEngine`에 알려 소스·버퍼를 해제하고 다시 만들게 함 |
| `ShaderInstanceAccessor` | 바닐라 셰이더 상태 캐시 무효화 |

GL 상태는 `GlBridge`가 프레임 끝에 마인크래프트가 기대하는 상태로 되돌립니다(`GlStateManager` 캐시와 일치).

## 프레임 흐름 (`core/GameEngine.frame`)

1. 입력 이벤트 처리 → `ScreenManager` (UI가 먼저, 처리 안 된 이벤트는 현재 화면으로)
2. 게임 세션 업데이트 (`GameSession.update`, 고정 스텝 `FixedTimestep`)
3. 카메라 드라이버(플레이어 / 메뉴 장면 / 편집기 / 컷신) → 월드 틱(시간·날씨) → 스트리밍
4. `WorldRenderer` 렌더 → `UiRenderer`로 UI·HUD
5. 체크포인트/자동 저장, 자기 테스트, 스크린샷

## 패키지 지도

| 영역 | 패키지 |
|---|---|
| 부트스트랩·통합 | `bootstrap`, `integration`, `mixin`, `platform` |
| 엔진 기반 | `math`, `util`, `engine/gl`, `engine/shader`, `engine/mesh`, `engine/texture`, `engine/material` |
| 렌더링 | `engine/renderer`, `engine/shadow`, `engine/reflection`, `engine/atmosphere`, `engine/weather`, `engine/particle`, `engine/scene`, `engine/camera`, `engine/animation` |
| 물리 | `engine/collision`, `engine/physics` |
| 월드 | `world/region`, `world/generation`, `world/structure`, `world/streaming` |
| UI | `font`, `ime`, `input`, `ui/core`, `ui/widget`, `ui/render`, `gui`, `localization`, `settings` |
| 게임플레이 | `gameplay`, `entity`, `npc`, `ai/*`, `infection`, `zombie`, `survivor`, `companion`, `community`, `item`, `inventory` |
| 이야기 | `mission`, `dialogue`, `story`, `boss`, `cinematic`, `ending` |
| 화면 | `menu`, `hud`, `screens`, `map`, `chat`, `console` |
| 저장·편집 | `save`, `editor` |
| 오디오 | `audio` (합성, OpenAL 재생, 음악·환경음 지휘 — docs/AUDIO.md) |
| 진단 | `diagnostics` (크래시 리포트, 안전 모드, F3, 자기 테스트) |

## 데이터

게임 내용은 `src/main/resources/assets/mineofduty/` 아래 JSON입니다:
`items/`, `characters/`, `missions/`, `dialogue/`, `story/`, `materials/`, `lang/`.
코드 변경 없이 임무·대사·기록을 추가할 수 있습니다(`docs/CAMPAIGN_GUIDE.md`, `docs/DIALOGUE_FORMAT.md`).

## 파일 위치 (게임 폴더 기준)

| 내용 | 경로 |
|---|---|
| 설정 | `config/mineofduty/settings.json` (+ `.bak`) |
| 저장 | `mineofduty/saves/*.mods`, 백업 `mineofduty/backups/` |
| 사용자 맵 | `mineofduty/maps/*.modmap` |
| 스크린샷 | `mineofduty/screenshots/` |
| 로그·크래시 리포트 | `mineofduty/logs/` |

저장 파일은 원자적 쓰기(임시 파일 → 이동), SHA-256 체크섬, 슬롯당 백업 순환, 버전 마이그레이션(`SaveMigration`)을 사용합니다. 슬롯·맵 이름은 `SafePaths`로 검증해 경로 탈출을 막습니다.
