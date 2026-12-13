package com.example.roleparty.game;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 목표 켜기/끄기·무작위 선택 테스트 (서버 없이 실행) */
class GoalPoolTest {

    /** 메모리에 '꺼 둔 목표' 목록을 저장 */
    private static final class Store {
        List<String> disabled;
    }

    private static GoalPool pool(Store store) {
        return new GoalPool(() -> store.disabled, list -> store.disabled = list);
    }

    @Test
    @DisplayName("목표는 30개, 이름·설명·아이콘·난이도가 모두 있고 표시 이름이 겹치지 않음")
    void thirtyGoals() {
        assertEquals(30, Goal.values().length);
        Set<String> names = new HashSet<>();
        for (Goal g : Goal.values()) {
            assertNotNull(g.icon(), g.name());
            assertNotNull(g.tier(), g.name());
            assertFalse(g.description().isBlank(), g.name());
            assertTrue(names.add(g.displayName()), "표시 이름 중복: " + g.displayName());
        }
    }

    @Test
    @DisplayName("설정이 없으면 전부 켜짐")
    void defaultsToAll() {
        assertEquals(EnumSet.allOf(Goal.class), pool(new Store()).enabled());
    }

    @Test
    @DisplayName("끄면 '꺼 둔 목록'에 저장, 다시 켜면 빠짐")
    void toggleSaves() {
        Store store = new Store();
        GoalPool pool = pool(store);
        assertTrue(pool.toggle(Goal.ENCHANT));
        assertFalse(pool.isEnabled(Goal.ENCHANT));
        assertEquals(List.of("ENCHANT"), store.disabled);
        assertTrue(pool.toggle(Goal.ENCHANT));
        assertTrue(pool.isEnabled(Goal.ENCHANT));
        assertTrue(store.disabled.isEmpty());
    }

    @Test
    @DisplayName("마지막 1개는 끌 수 없음")
    void cannotDisableLast() {
        Store store = new Store();
        Set<Goal> others = EnumSet.allOf(Goal.class);
        others.remove(Goal.CAKE);
        store.disabled = others.stream().map(Goal::name).toList();
        GoalPool pool = pool(store);
        assertEquals(Set.of(Goal.CAKE), pool.enabled());
        assertFalse(pool.toggle(Goal.CAKE));
    }

    @Test
    @DisplayName("무작위 선택은 켜진 목표 중에서만, 알 수 없는 이름은 무시")
    void randomOnlyFromEnabled() {
        Store store = new Store();
        store.disabled = List.of("diamond", "TAME_WOLF", "OLD_GOAL");
        GoalPool pool = pool(store);
        assertFalse(pool.isEnabled(Goal.DIAMOND));
        assertFalse(pool.isEnabled(Goal.TAME_WOLF));
        assertEquals(Goal.values().length - 2, pool.enabled().size());
        for (int i = 0; i < 300; i++) assertTrue(pool.enabled().contains(pool.random()));
    }

    @Test
    @DisplayName("이름으로 찾기 (대소문자·공백 무시)")
    void byName() {
        assertEquals(Goal.SNOW_GOLEM, GoalPool.byName(" snow_golem "));
        assertNull(GoalPool.byName("nope"));
    }

    @Test
    @DisplayName("상태 판정 목표와 이벤트 판정 목표 구분")
    void checkKinds() {
        for (Goal g : List.of(Goal.CAKE, Goal.IRON_ARMOR, Goal.WOOL_COLORS, Goal.LEVEL_15, Goal.SKY_HIGH, Goal.SHIELD)) {
            assertTrue(g.checkedByState(), g.name());
        }
        for (Goal g : List.of(Goal.TAME_WOLF, Goal.ENCHANT, Goal.SNOW_GOLEM, Goal.TAME_HORSE, Goal.TAME_CAT,
                Goal.BREED_ANIMALS, Goal.CATCH_FISH)) {
            assertFalse(g.checkedByState(), g.name());
        }
    }
}
