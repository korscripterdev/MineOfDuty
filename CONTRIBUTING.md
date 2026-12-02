# 기여 가이드

## 원칙

- 동작하지 않는 버튼, 빈 구현, 가짜 데이터는 넣지 않습니다. 아직 없는 기능은 숨기거나 문서에 "미구현"으로 적습니다.
- 확인하지 않은 API를 추측해 쓰지 않습니다. 마인크래프트 쪽은 공식 매핑 이름과 실제 메서드 서명을 확인한 뒤 Mixin을 작성합니다.
- 사용자에게 보이는 문자열은 모두 `lang/ko_kr.json`과 `lang/en_us.json`에 함께 넣습니다(`ContentIntegrityTest`가 검사).
- 게임 내용(임무·대사·기록·아이템)은 코드가 아니라 데이터 파일로 추가합니다.

## 커밋

- 논리 단위로 나누고, 영어로 간결하게 씁니다: `feat(editor): ...`, `fix(save): ...`, `render: ...`, `shader: ...`, `ui: ...`, `platform: ...`, `input: ...`, `build: ...`, `test: ...`, `docs: ...`, `chore: ...`, `refactor: ...`, `perf: ...`, `revert: ...`
- "Update", "WIP", "Phase 1 completed" 같은 의미 없는 메시지는 쓰지 않습니다.
- 강제 푸시, 히스토리 재작성, 원격 브랜치·태그 삭제는 하지 않습니다.

## 확인

```powershell
./gradlew build
./gradlew runSelfTest
```

`runSelfTest`는 실제 GPU에서 게임을 자동으로 진행합니다. 새 기능을 넣으면 `diagnostics/SelfTestScenarios`에 검사를 추가하고, 스크린샷(`run/mineofduty/screenshots/selftest`)을 눈으로 확인하세요.

## 코드 스타일

탭 들여쓰기, Java 17. 주석은 "왜"를 설명할 때만 씁니다. 라이선스는 GPL-3.0이며 기여도 같은 라이선스로 배포됩니다.
