# 빌드와 실행

## 요구 사항

- JDK: 따로 설치하지 않아도 됩니다. Gradle 툴체인이 Java 17을 자동으로 받아 씁니다(foojay resolver).
- Gradle: 저장소의 Wrapper(`gradlew`, Gradle 9.5.1)를 사용합니다.
- GPU: OpenGL 3.2 Core 이상 (Minecraft 1.20.1과 동일). 인스턴싱용 `ARB_instanced_arrays` 폴백 포함.

## 명령

| 명령 | 설명 |
|---|---|
| `./gradlew build` | 컴파일 → 단위 테스트 → `remapJar` → `checksumJar`. 결과물은 `build/libs/MineOfDutyProject-<버전>-mc1.20.1.jar`와 `.jar.sha256` |
| `./gradlew runClient` | 개발 클라이언트 실행 (`run/` 폴더 사용) |
| `./gradlew test` | 단위 테스트 (JUnit 5) |
| `./gradlew runSelfTest` | 통합 자기 테스트: 실제 게임을 1600×900으로 띄워 시나리오를 자동 진행하고 종료 |

`runSelfTest` 결과:

- `run/mineofduty/logs/selftest-report.json` — 각 검사의 통과/실패와 상세
- `run/mineofduty/screenshots/selftest/*.png` — 단계별 스크린샷

## 배포

`build/libs/`의 원격 매핑된 JAR 한 개만 배포합니다(`-dev`/`-sources` JAR 제외).
`.sha256` 파일로 무결성을 확인할 수 있습니다.

```powershell
Get-FileHash build/libs/MineOfDutyProject-0.1.0-alpha.1-mc1.20.1.jar -Algorithm SHA256
```

설치: Minecraft 1.20.1 + Fabric Loader 0.19.5 이상 프로필의 `mods/` 폴더에 JAR을 넣습니다. Fabric API는 필요 없습니다.

## 프로젝트 경로 관련 주의

- 프로젝트 폴더가 **OneDrive** 안에 있으면 Gradle이 `Failed to clean up stale outputs`로 실패할 수 있습니다. `build/resources`를 지우고 다시 실행하거나 OneDrive 밖으로 옮기세요.
- Windows에서 **한글 등 비 ASCII 폴더 이름**은 Java 런처가 `@argfile`을 시스템 코드 페이지로 읽어 테스트 클래스패스가 깨지는 문제가 있습니다. `build.gradle`은 Windows에서 테스트 클래스패스를 "pathing jar"(Gradle 사용자 홈 아래)에 담아 이 문제를 피합니다.

## CI

`.github/workflows/build.yml`이 Windows·Linux·macOS(x64, arm64)에서 빌드와 단위 테스트를 실행하고, Linux 빌드의 JAR과 SHA-256을 아티팩트로 올립니다.
GPU가 필요한 `runSelfTest`는 CI에서 실행하지 않습니다(호스티드 러너에 OpenGL 3.2 GPU가 없음).
