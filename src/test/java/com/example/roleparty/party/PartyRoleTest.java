package com.example.roleparty.party;

import com.example.roleparty.game.Role;
import com.example.roleparty.game.RoleAssignment;
import com.example.roleparty.util.Msg;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 역할 배정·교대 규칙 테스트 (서버 없이 실행) */
class PartyRoleTest {

    private static Party partyOf(int size) {
        Party party = new Party(1, UUID.randomUUID());
        for (int i = 1; i < size; i++) party.add(UUID.randomUUID());
        return party;
    }

    /** 이 교대 차수에서 모든 역할이 정확히 한 번씩 배정됐는지 */
    private static void assertAllRolesCoveredOnce(Party party, int rotation) {
        EnumSet<Role> seen = EnumSet.noneOf(Role.class);
        int total = 0;
        for (UUID m : party.members()) {
            Set<Role> roles = party.rolesOf(m, rotation);
            total += roles.size();
            seen.addAll(roles);
        }
        assertEquals(EnumSet.allOf(Role.class), seen, "모든 역할이 배정돼야 함 (rotation=" + rotation + ")");
        assertEquals(Role.values().length, total, "역할이 중복 배정되면 안 됨 (rotation=" + rotation + ")");
    }

    @Test
    @DisplayName("3인 파티: 매 교대마다 1인 1역할, 모든 역할 배정")
    void threeMembersOneRoleEach() {
        Party party = partyOf(3);
        for (int rotation = 0; rotation < 10; rotation++) {
            assertAllRolesCoveredOnce(party, rotation);
            for (UUID m : party.members()) {
                assertEquals(1, party.rolesOf(m, rotation).size());
            }
        }
    }

    @Test
    @DisplayName("3인 파티: 3번 교대하면 각자 세 역할을 모두 경험하고 원래대로 돌아옴")
    void threeMembersCycleThroughAllRoles() {
        Party party = partyOf(3);
        for (UUID m : party.members()) {
            EnumSet<Role> experienced = EnumSet.noneOf(Role.class);
            for (int rotation = 0; rotation < 3; rotation++) experienced.addAll(party.rolesOf(m, rotation));
            assertEquals(EnumSet.allOf(Role.class), experienced);
            assertEquals(party.rolesOf(m, 0), party.rolesOf(m, 3));
        }
    }

    @Test
    @DisplayName("교대하면 역할이 바뀜")
    void rotationChangesRole() {
        Party party = partyOf(3);
        for (UUID m : party.members()) {
            assertFalse(party.rolesOf(m, 0).equals(party.rolesOf(m, 1)));
        }
    }

    @Test
    @DisplayName("2인 파티: 모든 역할이 배정되고 한 명은 두 역할")
    void twoMembers() {
        Party party = partyOf(2);
        for (int rotation = 0; rotation < 6; rotation++) {
            assertAllRolesCoveredOnce(party, rotation);
        }
    }

    @Test
    @DisplayName("1인 파티: 혼자 세 역할 모두")
    void oneMember() {
        Party party = partyOf(1);
        UUID solo = party.members().getFirst();
        assertEquals(EnumSet.allOf(Role.class), party.rolesOf(solo, 0));
        assertEquals(EnumSet.allOf(Role.class), party.rolesOf(solo, 7));
    }

    @Test
    @DisplayName("파티원이 아니면 역할 없음")
    void nonMemberHasNoRole() {
        assertTrue(partyOf(3).rolesOf(UUID.randomUUID(), 0).isEmpty());
    }

    @Test
    @DisplayName("더미로 채운 테스트 파티도 역할 규칙이 같음")
    void dummyMembers() {
        Party party = partyOf(1);
        party.addDummy("더미1");
        party.addDummy("더미2");
        assertEquals(3, party.size());
        assertEquals(2, party.dummyCount());
        UUID real = party.leader();
        assertFalse(party.isDummy(real));
        for (int rotation = 0; rotation < 6; rotation++) {
            assertAllRolesCoveredOnce(party, rotation);
            assertEquals(1, party.rolesOf(real, rotation).size());
        }
    }

    @Test
    @DisplayName("리더가 나가면 남은 실제 플레이어가 리더, 실제 플레이어가 없으면 파티 비움")
    void leaderLeaves() {
        Party party = partyOf(2);
        UUID leader = party.leader();
        UUID other = party.members().get(1);
        party.addDummy("더미1");
        party.remove(leader);
        assertEquals(other, party.leader());
        party.remove(other);
        assertEquals(0, party.size());
    }

    @Test
    @DisplayName("파티 표식: A, B, C… 와 서로 다른 색, 파티원 여부")
    void partyTagAndColor() {
        Party a = new Party(1, UUID.randomUUID());
        Party b = new Party(2, UUID.randomUUID());
        assertEquals("A", a.letter());
        assertEquals("B", b.letter());
        assertFalse(a.color().equals(b.color()));
        assertEquals("<gold>[A]</gold>", a.tagMini());
        assertTrue(a.isMember(a.leader()));
        assertFalse(a.isMember(b.leader()));
    }

    @Test
    @DisplayName("파티장 넘기기: 실제 파티원에게만, 더미·비파티원·현재 파티장은 불가")
    void transferLeader() {
        Party party = partyOf(2);
        UUID leader = party.leader();
        UUID other = party.members().get(1);
        UUID dummy = party.addDummy("더미1");
        assertFalse(party.setLeader(dummy));
        assertFalse(party.setLeader(UUID.randomUUID()));
        assertFalse(party.setLeader(leader));
        assertTrue(party.setLeader(other));
        assertEquals(other, party.leader());
    }

    @Test
    @DisplayName("더미 강퇴하면 더미 수도 줄어듦")
    void removeDummy() {
        Party party = partyOf(1);
        UUID dummy = party.addDummy("더미1");
        party.addDummy("더미2");
        party.remove(dummy);
        assertEquals(2, party.size());
        assertEquals(1, party.dummyCount());
        assertFalse(party.isDummy(dummy));
    }

    @Test
    @DisplayName("시간 표시 형식 m:ss")
    void timeFormat() {
        assertEquals("3:00", Msg.time(180));
        assertEquals("0:09", Msg.time(9));
    }

    @Test
    @DisplayName("3인 중 1명 접속 끊김: 남은 2명이 세 역할을 빠짐없이 나눠 맡음")
    void offlineMemberRolesReassigned() {
        Party party = partyOf(3);
        UUID gone = party.members().get(1);
        java.util.function.Predicate<UUID> active = id -> !id.equals(gone);
        for (int rotation = 0; rotation < 6; rotation++) {
            assertTrue(party.rolesOf(gone, rotation, active).isEmpty(), "나간 사람은 역할 없음");
            EnumSet<Role> seen = EnumSet.noneOf(Role.class);
            int total = 0;
            for (UUID m : party.members()) {
                Set<Role> roles = party.rolesOf(m, rotation, active);
                total += roles.size();
                seen.addAll(roles);
            }
            assertEquals(EnumSet.allOf(Role.class), seen);
            assertEquals(Role.values().length, total);
        }
    }

    @Test
    @DisplayName("역할 담당자 조회는 rolesOf 와 일치, 전원 끊기면 담당자 없음")
    void holderMatchesRoles() {
        for (int size : new int[]{3, 4, 6}) {
            Party party = partyOf(size);
            UUID gone = party.members().get(0);
            java.util.function.Predicate<UUID> active = id -> !id.equals(gone);
            for (RoleAssignment.Mode mode : RoleAssignment.Mode.values()) {
                for (int rotation = 0; rotation < 6; rotation++) {
                    for (Role role : Role.values()) {
                        List<UUID> holders = party.holdersOf(role, rotation, active, mode);
                        assertFalse(holders.isEmpty(), "모든 역할에 담당자가 있어야 함");
                        for (UUID holder : holders) assertTrue(party.rolesOf(holder, rotation, active, mode).contains(role));
                    }
                    for (UUID s : party.supporters(rotation, active, mode)) {
                        assertTrue(party.rolesOf(s, rotation, active, mode).isEmpty());
                    }
                }
            }
            assertTrue(party.holdersOf(Role.BREAKER, 0, id -> false, RoleAssignment.Mode.SHARE).isEmpty());
        }
    }

    @Test
    @DisplayName("모두 접속 중이면 재배정 판정과 기본 배정이 같음")
    void allActiveSameAsDefault() {
        Party party = partyOf(3);
        for (int rotation = 0; rotation < 5; rotation++) {
            for (UUID m : party.members()) {
                assertEquals(party.rolesOf(m, rotation), party.rolesOf(m, rotation, id -> true));
            }
        }
    }
}
