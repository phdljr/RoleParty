package com.example.roleparty.game;

import java.util.EnumSet;
import java.util.Set;

/**
 * 역할 배정 규칙 (서버 API 없이 동작해 단위 테스트 가능).
 *
 * 파티원은 교대할 때마다 '자리'를 한 칸씩 옮긴다: 자리 = (순번 - 교대 횟수) mod 인원.
 *  - 3명: 자리 0·1·2 가 파괴·설치·엔티티 → 1인 1역할
 *  - 3명 미만: 한 명이 여러 역할 (자리 = 역할 번호 mod 인원)
 *  - 3명 초과: {@link Mode} 에 따라
 *      SHARE   자리 번호 mod 3 의 역할 → 모두 역할 1개씩, 같은 역할을 2명 이상이 함께 맡음
 *              (4명: 2·1·1명, 5명: 2·2·1명, 6명: 2·2·2명. 함께 맡는 짝은 교대마다 바뀜)
 *      SUPPORT 자리 0~2 만 역할, 나머지는 '지원' (조합·상자·줍기 같은 공용 행동만 가능)
 * 어느 방식이든 인원만큼 교대하면 모든 파티원이 모든 자리를 한 번씩 거친다.
 */
public final class RoleAssignment {

    /** 3명보다 많을 때 남는 인원 처리 */
    public enum Mode {
        SHARE("역할 나눠 맡기"),
        SUPPORT("남는 사람은 지원");

        private final String label;

        Mode(String label) { this.label = label; }

        public String label() { return label; }
    }

    private static final int ROLE_COUNT = Role.values().length;

    private RoleAssignment() {}

    /** 교대 횟수에 따른 자리 번호 (0 ~ size-1) */
    public static int slot(int index, int size, int rotation) {
        return Math.floorMod(index - rotation, size);
    }

    /**
     * @param index    역할을 나눠 받는 파티원 중 순번 (0부터)
     * @param size     역할을 나눠 받는 파티원 수
     * @param rotation 교대 횟수
     */
    public static Set<Role> roles(int index, int size, int rotation, Mode mode) {
        Set<Role> roles = EnumSet.noneOf(Role.class);
        if (size <= 0 || index < 0 || index >= size) return roles;
        int slot = slot(index, size, rotation);
        for (Role r : Role.values()) {
            if (holds(r.ordinal(), slot, size, mode)) roles.add(r);
        }
        return roles;
    }

    private static boolean holds(int role, int slot, int size, Mode mode) {
        if (size < ROLE_COUNT) return role % size == slot;   // 적으면 한 명이 여러 역할
        if (mode == Mode.SUPPORT) return role == slot;      // 자리 3 이상은 지원
        return role == slot % ROLE_COUNT;                    // 같은 역할을 여럿이
    }
}
