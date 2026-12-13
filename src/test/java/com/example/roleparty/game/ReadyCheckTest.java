package com.example.roleparty.game;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 파티 준비 상태 테스트 (서버 없이 실행) */
class ReadyCheckTest {

    private static List<UUID> members(int n) {
        List<UUID> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(UUID.randomUUID());
        return list;
    }

    @Test
    @DisplayName("준비 → 해제 전환")
    void toggle() {
        ReadyCheck r = new ReadyCheck();
        List<UUID> m = members(3);
        assertFalse(r.isReady(1, m));
        assertTrue(r.toggle(1, m));
        assertTrue(r.isReady(1, m));
        assertFalse(r.toggle(1, m));
        assertFalse(r.isReady(1, m));
    }

    @Test
    @DisplayName("파티원이 들어오거나 나가면 준비가 풀림")
    void compositionChangeUnreadies() {
        ReadyCheck r = new ReadyCheck();
        List<UUID> m = members(3);
        r.toggle(1, m);
        List<UUID> joined = new ArrayList<>(m);
        joined.add(UUID.randomUUID());
        assertFalse(r.isReady(1, joined));
        assertFalse(r.isReady(1, m.subList(0, 2)));
        // 바뀐 구성으로 다시 누르면 새로 준비
        assertTrue(r.toggle(1, joined));
        assertTrue(r.isReady(1, joined));
    }

    @Test
    @DisplayName("파티별로 따로, 없어진 파티 정리와 전체 해제")
    void perPartyAndClear() {
        ReadyCheck r = new ReadyCheck();
        List<UUID> a = members(3);
        List<UUID> b = members(3);
        r.toggle(1, a);
        r.toggle(2, b);
        r.retain(Set.of(2));
        assertFalse(r.isReady(1, a));
        assertTrue(r.isReady(2, b));
        r.clear();
        assertFalse(r.isReady(2, b));
    }
}
