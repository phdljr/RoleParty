package com.example.roleparty.game;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 3명 초과 파티의 역할 배정 규칙 테스트 (서버 없이 실행) */
class RoleAssignmentTest {

    /** 한 교대에서 역할별 담당 인원 */
    private static Map<Role, Integer> counts(int size, int rotation, RoleAssignment.Mode mode) {
        Map<Role, Integer> counts = new EnumMap<>(Role.class);
        for (Role r : Role.values()) counts.put(r, 0);
        for (int i = 0; i < size; i++) {
            for (Role r : RoleAssignment.roles(i, size, rotation, mode)) counts.merge(r, 1, Integer::sum);
        }
        return counts;
    }

    @Test
    @DisplayName("나눠 맡기: 4~9명 모두 역할 1개씩, 역할별 인원 차이는 최대 1명")
    void shareGivesEveryoneOneRole() {
        for (int size = 4; size <= 9; size++) {
            for (int rotation = 0; rotation < size * 2; rotation++) {
                for (int i = 0; i < size; i++) {
                    assertEquals(1, RoleAssignment.roles(i, size, rotation, RoleAssignment.Mode.SHARE).size(),
                            "size=" + size + " rotation=" + rotation + " i=" + i);
                }
                Map<Role, Integer> c = counts(size, rotation, RoleAssignment.Mode.SHARE);
                int min = c.values().stream().mapToInt(Integer::intValue).min().orElseThrow();
                int max = c.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
                assertTrue(min >= 1 && max - min <= 1, "size=" + size + " counts=" + c);
            }
        }
        assertEquals(Map.of(Role.BREAKER, 2, Role.BUILDER, 2, Role.ENTITY, 2), counts(6, 0, RoleAssignment.Mode.SHARE));
    }

    @Test
    @DisplayName("지원: 4~9명 중 3명만 역할 1개씩, 나머지는 역할 없음")
    void supportLeavesExtraWithoutRole() {
        for (int size = 4; size <= 9; size++) {
            for (int rotation = 0; rotation < size * 2; rotation++) {
                int withRole = 0;
                for (int i = 0; i < size; i++) {
                    Set<Role> roles = RoleAssignment.roles(i, size, rotation, RoleAssignment.Mode.SUPPORT);
                    assertTrue(roles.size() <= 1);
                    if (!roles.isEmpty()) withRole++;
                }
                assertEquals(3, withRole, "size=" + size);
                assertEquals(Map.of(Role.BREAKER, 1, Role.BUILDER, 1, Role.ENTITY, 1),
                        counts(size, rotation, RoleAssignment.Mode.SUPPORT));
            }
        }
    }

    @Test
    @DisplayName("인원만큼 교대하면 모든 파티원이 모든 자리를 한 번씩 거침 (세 역할 모두 경험)")
    void everyoneVisitsEverySlot() {
        for (int size = 1; size <= 9; size++) {
            for (int i = 0; i < size; i++) {
                boolean[] seen = new boolean[size];
                for (int rotation = 0; rotation < size; rotation++) seen[RoleAssignment.slot(i, size, rotation)] = true;
                for (boolean b : seen) assertTrue(b, "size=" + size + " i=" + i);
                for (RoleAssignment.Mode mode : RoleAssignment.Mode.values()) {
                    Set<Role> all = java.util.EnumSet.noneOf(Role.class);
                    for (int rotation = 0; rotation < Math.max(size, 3); rotation++) {
                        all.addAll(RoleAssignment.roles(i, size, rotation, mode));
                    }
                    assertEquals(java.util.EnumSet.allOf(Role.class), all, "size=" + size + " mode=" + mode);
                }
            }
        }
    }

    @Test
    @DisplayName("3명 이하는 두 방식이 같고 기존 규칙(1~2명은 여러 역할)과 동일")
    void upToThreeUnchanged() {
        for (int size = 1; size <= 3; size++) {
            for (int rotation = 0; rotation < 6; rotation++) {
                int total = 0;
                for (int i = 0; i < size; i++) {
                    Set<Role> share = RoleAssignment.roles(i, size, rotation, RoleAssignment.Mode.SHARE);
                    assertEquals(share, RoleAssignment.roles(i, size, rotation, RoleAssignment.Mode.SUPPORT));
                    total += share.size();
                }
                assertEquals(3, total, "역할 3개가 빠짐없이 한 번씩");
            }
        }
    }

    @Test
    @DisplayName("4명 나눠 맡기: 같은 역할을 맡는 짝이 교대마다 바뀜")
    void sharedPairChanges() {
        java.util.Set<String> pairs = new java.util.HashSet<>();
        for (int rotation = 0; rotation < 4; rotation++) {
            StringBuilder pair = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                if (RoleAssignment.roles(i, 4, rotation, RoleAssignment.Mode.SHARE).contains(Role.BREAKER)) pair.append(i);
            }
            pairs.add(pair.toString());
        }
        assertTrue(pairs.size() > 1, "짝이 항상 같으면 안 됨: " + pairs);
    }
}
