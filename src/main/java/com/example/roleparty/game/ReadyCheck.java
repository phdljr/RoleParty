package com.example.roleparty.game;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 파티별 '준비' 상태 (서버 API 없이 동작해 단위 테스트 가능).
 * 준비할 때의 파티원 구성을 기억해 두고, 파티원이 들어오거나 나가 구성이 바뀌면 자동으로 준비가 풀린다.
 */
public final class ReadyCheck {

    /** 파티 id → 준비했을 때의 파티원 목록 */
    private final Map<Integer, List<UUID>> ready = new HashMap<>();

    /** 준비/준비 해제 전환. @return 바뀐 뒤 준비 상태 */
    public boolean toggle(int partyId, List<UUID> members) {
        if (isReady(partyId, members)) {
            ready.remove(partyId);
            return false;
        }
        ready.put(partyId, List.copyOf(members));
        return true;
    }

    /** 준비했고, 그 뒤로 파티원 구성이 그대로인지 */
    public boolean isReady(int partyId, List<UUID> members) {
        List<UUID> snapshot = ready.get(partyId);
        return snapshot != null && snapshot.equals(members);
    }

    public void unready(int partyId) {
        ready.remove(partyId);
    }

    /** 없어진 파티의 기록 정리 */
    public void retain(Set<Integer> partyIds) {
        ready.keySet().retainAll(partyIds);
    }

    /** 게임 시작·종료 시 모두 해제 */
    public void clear() {
        ready.clear();
    }
}
