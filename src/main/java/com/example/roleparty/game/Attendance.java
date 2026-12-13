package com.example.roleparty.game;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 게임 중 접속 상태 추적 (서버 API 없이 동작해 단위 테스트 가능)
 *  - 이번 게임에 한 번이라도 들어온 파티원 (처음 들어오면 초기화·시작 지점 이동)
 *  - 파티원 전원이 접속하지 않은 시간 → 일정 시간이 넘으면 탈락
 */
public final class Attendance {

    public enum Status {
        /** 접속 중인 파티원이 있음 */
        PRESENT,
        /** 전원 접속 끊김, 아직 탈락 전 */
        ABSENT,
        /** 이번 확인에서 탈락 */
        ELIMINATED
    }

    private final Set<UUID> joined = new HashSet<>();
    private final Map<Integer, Integer> absentSeconds = new HashMap<>();
    private final Set<Integer> eliminated = new HashSet<>();
    private int startingParties;

    /** 게임 시작 시 초기화 */
    public void reset(int startingParties) {
        joined.clear();
        absentSeconds.clear();
        eliminated.clear();
        this.startingParties = startingParties;
    }

    public int startingParties() { return startingParties; }

    public void markJoined(UUID player) { joined.add(player); }

    public boolean hasJoined(UUID player) { return joined.contains(player); }

    public boolean isEliminated(int partyId) { return eliminated.contains(partyId); }

    public int absentSeconds(int partyId) { return absentSeconds.getOrDefault(partyId, 0); }

    /**
     * 1초마다 파티별로 호출.
     * @param anyOnline      접속 중인 (실제) 파티원이 있는지
     * @param forfeitSeconds 이 시간 넘게 전원이 없으면 탈락 (0 이면 탈락 없음)
     */
    public Status tick(int partyId, boolean anyOnline, int forfeitSeconds) {
        if (eliminated.contains(partyId)) return Status.ABSENT;
        if (anyOnline) {
            absentSeconds.remove(partyId);
            return Status.PRESENT;
        }
        int seconds = absentSeconds.merge(partyId, 1, Integer::sum);
        if (forfeitSeconds > 0 && seconds >= forfeitSeconds) {
            eliminated.add(partyId);
            return Status.ELIMINATED;
        }
        return Status.ABSENT;
    }
}
