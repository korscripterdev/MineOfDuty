# 맵 파일 형식 (`.modmap`, 버전 1)

UTF-8 JSON 한 개. 원자적으로 저장됩니다(임시 파일 → 이동). 최대 8 MB.

```json
{
  "format": "mineofduty-map",
  "version": 1,
  "name": "강가의 밤",
  "author": "korscripterdev",
  "description": "다리 밑에서 버티기",
  "timeOfDay": 21.5,
  "weather": "RAIN",
  "objects": [
    {"prop": "car_0", "x": 104.2, "y": 6.1, "z": -1150.0, "yaw": 1.57, "scale": 1.0}
  ],
  "markers": [
    {"type": "spawn", "x": 96.0, "y": 6.0, "z": -1120.0, "yaw": 3.14},
    {"type": "runner", "x": 120.0, "y": 6.0, "z": -1160.0, "yaw": 0.0}
  ]
}
```

## 필드와 검증 (`editor/MapDocument.fromJson`)

| 필드 | 규칙 |
|---|---|
| `format` | 반드시 `mineofduty-map` |
| `version` | 1 이상, 현재 버전(1) 이하. 더 새 버전은 거부 |
| `name`, `author` | 64자 이하, `description` 600자 이하. 제어 문자 금지(설명의 줄바꿈 제외) |
| `timeOfDay` | 0 이상 24 미만 (시) |
| `weather` | CLEAR, CLOUDY, RAIN, STORM, FOG, SNOW |
| `objects` | 최대 4000개. `prop`은 이 빌드의 소품 라이브러리에 있는 이름만 허용(경로·외부 파일 참조 불가) |
| `markers` | 최대 400개. `type`: spawn, survivor, walker, runner, bloater, lurker, glimmer. spawn은 최대 1개(플레이하려면 1개 필요) |
| 좌표 | 유한한 숫자, 절댓값 4096 이하 (미터, Y 위) |
| `yaw` | 라디안, 0 = −Z 방향을 바라봄 |
| `scale` | 0.25 ~ 4 |

맵 id(파일 이름)는 `SafePaths.isSafeName`을 통과해야 하며, 맵 폴더 밖으로 나가는 경로는 거부됩니다.
`MapDocumentTest`가 왕복 저장과 잘못된 입력 거부를 검사합니다.

## 버전 관리

형식을 바꿀 때는 `VERSION`을 올리고, 이전 버전을 읽는 변환을 `fromJson`에 추가합니다. 이전 버전 파일은 계속 읽을 수 있어야 합니다.
