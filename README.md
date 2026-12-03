# Mine of Duty

> 문명은 무너졌고, 지구는 다시 깨어나고 있다. 우리는 아직 끝나지 않았다.

**Mine of Duty**는 Minecraft Java Edition 1.20.1 + Fabric Loader 위에서 실행되는 오프라인 스토리 중심 오픈월드 좀비 생존 FPS입니다.
마인크래프트의 블록 월드·UI·HUD·폰트·입력·렌더링을 사용하지 않는 **Total Conversion**으로, 게임 화면은 전부 자체 OpenGL/GLSL 렌더러와 자체 UI 프레임워크가 그립니다.

- 모드 ID: `mineofduty` · 패키지: `team.korscripterdev.mineofduty` · 제작: **korscripterdev**
- 라이선스: **GNU GPL 3.0** (`LICENSE`) · 사용 폰트: Pretendard (SIL OFL 1.1)
- 싱글플레이 전용, 단일 JAR, Fabric API 불필요

## 게임 개요

보랏빛 안개 이후 사람과 자연의 "박자"가 뒤틀렸습니다. 감염자는 죽은 것이 아니라 잠든 사람입니다.
플레이어는 펄스 카빈으로 감염자를 **쓰러뜨리고**, 치료제 주사기로 **되돌려** 놓습니다.
치료된 낯선 감염자는 새 이름과 성격을 가진 독립된 사람으로 깨어나, 동료가 되거나 공동체로 가거나 떠나거나 — 드물게는 배신합니다.

- 다섯 명의 고유 동료(한서윤·강도현·류지아·마태오·백시온) — 관계·기억·성격·스트레스, 서로 대화하고 감염된 동료를 치료
- 감염 단계(의심 → 초기 → 진행 → 완전 감염) · 치료 → 회복, 동료도 감염될 수 있고 되돌릴 수 있음
- 데이터 기반 캠페인 12장 + 동료/숨겨진 임무, 기록물, 상황 대사(바크), 분기 대화
- 보스 4종(컨덕터·매트리아크·천문학자·워든)과 고유 기믹
- 첨탑의 지구 유지 구슬 → 실시간 복원 파동 엔딩 → 크레딧 → 회복된 세계 자유 탐험
- 맵 편집기 + Play-in-Editor, 사용자 맵 목록

## 빠른 시작

```powershell
./gradlew runClient       # 개발 실행
./gradlew build           # build/libs/MineOfDutyProject-<버전>-mc1.20.1.jar 와 .sha256 생성
./gradlew test            # 단위 테스트
./gradlew runSelfTest     # 실제 GPU로 게임을 자동 플레이하는 통합 테스트(스크린샷·리포트 생성)
```

배포용 JAR은 `build/libs/`의 원격 매핑된(remapped) JAR 하나이며, Fabric Loader 0.19.5 이상이 설치된 1.20.1 인스턴스의 `mods/` 폴더에 넣으면 됩니다.
자세한 내용은 [docs/BUILDING.md](docs/BUILDING.md)를 보세요.

## 조작 (기본값, 설정에서 변경 가능)

| 동작 | 키 | 동작 | 키 |
|---|---|---|---|
| 이동 | W A S D | 달리기 / 웅크리기 / 점프 | Shift / Ctrl / Space |
| 상호작용(대화·치료·뒤지기) | E | 발사 / 조준 / 재장전 | 좌클릭 / 우클릭 / R |
| 주사기 사용 | Q | 손전등 | F |
| 인벤토리 / 지도 / 일지 | Tab / M / J | 동료 명령(대기·따라오기) | G |
| 채팅·명령어 | Enter | HUD 숨기기 / 스크린샷 / 디버그 | F1 / F2 / F3 |
| 한/영 전환 | 한/영 키(오른쪽 Alt) 또는 Shift+Space | 일시 정지 | Esc |

## 문서

| 문서 | 내용 |
|---|---|
| [BUILDING](docs/BUILDING.md) | 빌드, 실행, 테스트, 릴리스 |
| [ARCHITECTURE](docs/ARCHITECTURE.md) | 마인크래프트 위에 올린 구조, 프레임 흐름, 패키지 지도 |
| [SHADER_GUIDE](docs/SHADER_GUIDE.md) | 렌더 패스, 셰이더 전처리, 머티리얼 |
| [AI_SYSTEM](docs/AI_SYSTEM.md) · [NPC_SYSTEM](docs/NPC_SYSTEM.md) | NPC 두뇌, 기억·관계, 감염·치료·결정 |
| [CAMPAIGN_GUIDE](docs/CAMPAIGN_GUIDE.md) · [DIALOGUE_FORMAT](docs/DIALOGUE_FORMAT.md) | 임무·대사 데이터 형식 |
| [EDITOR_GUIDE](docs/EDITOR_GUIDE.md) · [MAP_FORMAT](docs/MAP_FORMAT.md) | 맵 편집기, 맵 파일 형식 |
| [AUDIO](docs/AUDIO.md) | 소리 합성, 음악·환경음 전환, 재생 구조 |
| [PLATFORM_SUPPORT](docs/PLATFORM_SUPPORT.md) · [TROUBLESHOOTING](docs/TROUBLESHOOTING.md) | 지원 환경, 문제 해결 |
| [CONTRIBUTING](CONTRIBUTING.md) · [CHANGELOG](CHANGELOG.md) · [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES.md) | 기여, 변경 기록, 외부 자료 |

## 현재 상태 (정직한 요약)

이 프로젝트는 **알파** 단계입니다. 구현·검증 범위와 아직 없는 기능은 [CHANGELOG](CHANGELOG.md)의 "알려진 한계"에 정리되어 있습니다.
오디오는 전부 코드로 합성합니다(효과음·환경음·상황별 음악). 대사에는 녹음된 음성 대신 화자 목소리 높이의 짧은 음절 소리가 붙습니다. 보스 4종과 엔딩(승강기 → 지구 구슬)은 자동 통합 테스트가 실제 조작 경로(조준·발사 버튼·상호작용)로 끝까지 진행해 검증합니다. 캠페인 12장 전체를 사람이 처음부터 끝까지 플레이해 본 것은 아닙니다.
