# AI 시스템

NPC 두뇌는 사람과 감염자가 다릅니다. 둘 다 같은 `Npc` 객체를 쓰며 감염 상태에 따라 두뇌가 바뀝니다.

## 사람: Utility + GOAP (`ai/decision/HumanBrain`)

1. **목표 선택 (Utility)** — FOLLOW, WAIT, FIGHT, FLEE, TREAT, REST, SOCIALIZE, WANDER, SCAVENGE, EXPLORE, RESCUE, PLAYFUL, RETURN_HOME에 점수를 매깁니다. 입력은 성격(호기심·신중함·사교성·친절·불안·용기·유머·독립성), 피로·허기·스트레스·기분, 지각한 위협, 명령(대기/따라오기), 상태(동행/거점/고립 등)입니다.
2. **계획 (GOAP, `GoapPlanner`)** — 목표를 사실 집합으로 바꾸고 행동(`fetch_syringe`, `goto_patient`, `inject`, `goto_survivor`, `escort_home` …)의 비용 최소 순서를 찾습니다.
3. **실행** — 계획 단계를 매 틱 진행하고, 실패하면 계획을 버려 다음 결정 때 다시 세웁니다.

예: 의무 기술이 높은 동료(서윤)는 감염된 동료를 보면 → 주사기가 없으면 거점의 의약품으로 주사기를 만들어 오고 → 환자에게 가서 → 주사합니다. 이 흐름은 `runSelfTest`에서 실제로 검증됩니다.

## 감염자: Behavior Tree (`zombie/InfectedBrain`, `ai/behavior/BehaviorTree`)

배회 → 소리/시야 감지(`ai/perception/Perception`: 시야각·거리·차폐 레이캐스트·소음) → 추적 → 공격(물기 = 감염 노출) → 잃어버리면 마지막 위치 수색.
유형(`InfectedType`): 워커, 러너, 블로터, 러커, 글리머 — 속도·내구·시야·청각·감염력이 다릅니다.
펄스 피해로 체력이 0이 되면 죽지 않고 **쓰러짐(downed)** 상태가 되어 45~65초 뒤 다시 일어납니다. 쓰러진 동안 치료할 수 있습니다.

## 길찾기 (`ai/navigation`)

- `NavGrid`: 충돌 월드에서 32×32 셀 타일을 필요할 때 만들어 캐시(층 구분, 경사·계단 높이 허용, 에이전트 반경)
- `PathFinder`: A* + 문자열 당기기(string pulling)로 웨이포인트 단순화
- `PathService`: 프레임당 시간 예산 안에서 요청을 처리

## AI LOD와 예산

플레이어와의 거리로 FULL(<70m, 매 스텝) / MEDIUM(<220m, 0.25초마다, 충돌 없는 이동) / LOW(2초마다)로 나눕니다.
설정의 "AI 계산 예산"을 넘기면 그 프레임의 나머지 FULL NPC는 물리만 진행합니다. F3 오버레이에 단계별 수와 소요 시간이 표시됩니다.

## 기억과 관계

- `ai/memory/MemoryStore`: 유형(대화·도움·피해·치료·약속·구조·선물·상실·물림 …), 대상, 중요도, 감정값, 핵심 기억 여부. 시간이 지나면 약해지고, 가득 차면 가장 약한 비핵심 기억을 잊습니다.
- `ai/relationship/RelationshipGraph`: 방향성 있는 신뢰·호감·친숙·원한 → 친구/동료/신뢰/경쟁/불신/중립 유형. 대화 선택지, 선물, 치료, 배신이 값을 바꿉니다.
