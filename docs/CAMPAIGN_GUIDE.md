# 캠페인 가이드

임무는 `missions/campaign.json`(메인 12장)과 `missions/side.json`(동료·숨겨진 임무)에 있는 데이터입니다. 엔진(`mission/MissionEngine`)은 임무 내용을 몰라도 됩니다.

## 임무 구조

```json
{
  "id": "side_sion_mast", "kind": "COMPANION", "autoStart": true,
  "requires": ["mission:m01_first_light"],
  "title": {"ko": "...", "en": "..."}, "summary": {"ko": "...", "en": "..."},
  "onStart": [ ...actions ], "onComplete": [ ...actions ],
  "failIf": [{"type": "npc_dead", "npc": "jia"}],
  "stages": [
    {"any": false,
     "objectives": [{"id": "parts", "type": "collect", "item": "radio_part", "count": 2,
                     "marker": "poi_id", "optional": false, "text": {"ko": "...", "en": "..."}}],
     "onComplete": [ ...actions ]}
  ]
}
```

- `kind`: MAIN, SIDE, HIDDEN, COMPANION, RESCUE
- `requires`: `mission:<id>`(완료), `flag:<flag>`, `!flag:<flag>`. `autoStart`면 조건이 맞는 순간 시작
- 단계는 모든(또는 `any: true`면 하나의) 필수 목표가 끝나면 넘어갑니다

## 목표 유형

| 유형 | 파라미터 | 진행 |
|---|---|---|
| `reach` | `area` | 지역 진입 이벤트 |
| `talk` | `npc` (id 또는 `any`), `topic` | 대화 종료 |
| `interact` | `poi` | 상호작용 |
| `read` | `record` (id 또는 `any`) | 기록 읽기 |
| `cure` | `npc` (id, `any`, `stranger`) | 치료 완료 |
| `defeat` | `boss` | 보스 처치 |
| `down` | — | 감염자 쓰러뜨림 |
| `rescue` | `npc` (id 또는 `any`) | 생존자 구조 |
| `use` | `item` | 아이템 사용 |
| `flag` | `flag` | 플래그가 참 |
| `collect` | `item`, `count` | 보유 수량 |
| `be_in` | `area` | 현재 그 지역 안 |
| `community_size` | `community`, `count` | 인원 |
| `wait_hours` | `count` | 단계 시작 후 게임 시간 |
| `escort` | `npc`, `area` | 그 NPC가 지역에 있음 |
| `npc_healthy` | `npc` | 감염되지 않음 |

자동 플래그: `record:<id>`(읽음), `visited:<지역>`(방문), `mission:<id>`(완료). 지역 진입·임무 완료를 따로 기록하지 않아도 조건으로 쓸 수 있습니다.

## 액션

`set_flag`, `give_item`, `take_item`, `start_mission`, `bark`, `subtitle`, `notice`, `infect`, `spawn_infected`, `weather`, `time`, `npc_status`, `relation`, `community_trust`, `give_npc_syringes`, `checkpoint`.
`ContentIntegrityTest`가 모든 임무의 액션 이름, 아이템 id, 참조 임무를 검사합니다.

## 실패와 재시도

`failIf`가 맞으면 임무가 실패하고 일지에서 "다시 도전"할 수 있습니다. 체크포인트(목표 완료·보스 처치 때 자동 저장)에서 다시 시작할 수도 있습니다.

## 캠페인 흐름

1 첫 햇살(캠프) → 2 신호 → 3 헬릭스 연구소(치료제) → 4 피험자 0 → 5 자비(치료 3회) → 6 메도라이트 → 7 컨덕터(발전소) → 8 매트리아크(지하철) → 9 천문학자(천문대) → 10 긴 길 → 11 워든(첨탑 발치) → 12 복원(구슬, 엔딩)
