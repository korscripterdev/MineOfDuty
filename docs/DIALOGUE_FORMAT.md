# 대사 데이터 형식

## 바크 — `dialogue/barks.json`

```json
{"lines": [
  {"id": "trv_night_1", "trigger": "travel_night", "speaker": "seoyun",
   "if": {"flag": "knows_spire", "trustMin": "0.5"},
   "ko": "...", "en": "...", "priority": 1, "cooldown": 600}
]}
```

- `speaker`: 특정 id(`seoyun`), `any`, `companion`(고유 동료), `survivor`(그 외), `trait:<성격>` (curious, cautious, sociable, kind, anxious, brave, playful, independent)
- 특정 인물 줄은 가중치가 3배라 일반 줄보다 잘 뽑힙니다
- `if` 조건: `flag`, `notFlag`, `trustMin`, `moodBelow`, `moodAbove`, `night`, `weather`, `infected`, `memory`(기억 유형), `partySizeMin`, `cures`, `restored`

주요 트리거: `travel`, `travel_<지역유형>`, `travel_night`, `travel_rain`, `weather_<날씨>`, `discover_<지역유형>`, `combat`, `flee`, `bitten`, `companion_turned`, `treating`, `cured_stranger`, `cured_companion`, `witness_cure`, `decision_join|camp|other|alone|later`, `gift`, `gift_loved`, `revive`, `found_cure`, `chat`, `playful`, `player_spoke`, `banter_reply`, `rescue_found`, `rescue_home`, `delivered`, `boss_defeated`, `ending`, 그리고 임무 액션 `bark`가 부르는 `m_*` 트리거.

## 대화 — `dialogue/conversations.json`

```json
{"conversations": [
  {"id": "sion_quiet", "npc": "sion", "once": true, "requires": "mission:m03_helix", "mission": "",
   "prompt": {"ko": "왜 그렇게 말이 없어?", "en": "..."}, "start": "a",
   "nodes": {
     "a": {"text": {"ko": "...", "en": "..."},
           "choices": [{"id": "listen", "text": {...}, "next": "b",
                        "effects": [{"do": "trust", "affinity": 0.08, "trust": 0.12}]}]},
     "b": {"text": {...}, "effects": [...], "next": ""}
   }}
]}
```

- `npc`: 특정 id, `companion`, `any`(이름 있는 모든 사람)
- `once`: 사람마다 한 번 (`conv:<id>:<npc>` 플래그로 기록)
- `requires`: 플래그 하나, `mission`: 진행 중이어야 하는 임무
- 선택지가 없는 노드는 "계속" 버튼으로 `next`로 갑니다. `next`가 비면 대화가 끝나고 `NpcTalked(npc, 대화id)` 이벤트가 나갑니다(임무의 `talk`+`topic` 목표에 사용).
- 효과: `trust`(affinity, trust), `flag`(flag, value), `give`(item, count), `memory`(type, detail=언어 키, importance, valence, core), `mission`(시작), `mood`(amount)

## 기록 — `story/records.json`

`{"records": [{"id", "title": {ko,en}, "author": {ko,en}, "body": {ko,en}}]}`. 월드의 RECORD/TERMINAL 지점이 `record` 속성으로 id를 가리킵니다.

## 검사

`ContentIntegrityTest`가 대화 노드 연결, 효과 종류, 아이템 id, 기억 문구 키, 바크 id 중복, 한/영 양쪽 존재를 검사합니다.
