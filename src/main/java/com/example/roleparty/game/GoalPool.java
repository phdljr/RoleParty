package com.example.roleparty.game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 무작위 후보로 쓸 목표 관리.
 * '꺼 둔 목표' 목록(config 의 goals.disabled)으로 저장하므로, 플러그인에 새 목표가 추가되면 자동으로 켜진다.
 * 항상 1개 이상 켜져 있도록 마지막 목표는 끌 수 없다.
 */
public final class GoalPool {

    /** 저장된 '꺼 둔 목표' 이름 목록 (없으면 null = 전부 켜짐) */
    private final Supplier<List<String>> savedDisabled;
    private final Consumer<List<String>> saver;

    public GoalPool(Supplier<List<String>> savedDisabled, Consumer<List<String>> saver) {
        this.savedDisabled = savedDisabled;
        this.saver = saver;
    }

    /** 켜진 목표 (알 수 없는 이름은 무시, 전부 꺼져 있으면 전부 켜진 것으로) */
    public Set<Goal> enabled() {
        Set<Goal> goals = EnumSet.allOf(Goal.class);
        goals.removeAll(parse(savedDisabled.get()));
        return goals.isEmpty() ? EnumSet.allOf(Goal.class) : goals;
    }

    public boolean isEnabled(Goal goal) {
        return enabled().contains(goal);
    }

    /** 켜기/끄기. @return 바뀌었으면 true (마지막 하나를 끄려 하면 false) */
    public boolean toggle(Goal goal) {
        Set<Goal> goals = enabled();
        if (goals.contains(goal)) {
            if (goals.size() == 1) return false;
            goals.remove(goal);
        } else {
            goals.add(goal);
        }
        Set<Goal> disabled = EnumSet.allOf(Goal.class);
        disabled.removeAll(goals);
        saver.accept(disabled.stream().map(Goal::name).toList());
        return true;
    }

    /** 켜진 목표 중 하나를 무작위로 */
    public Goal random() {
        List<Goal> goals = new ArrayList<>(enabled());
        return goals.get(ThreadLocalRandom.current().nextInt(goals.size()));
    }

    /** 목표 이름 → Goal (대소문자 무시). 없으면 null */
    public static Goal byName(String name) {
        try {
            return Goal.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Set<Goal> parse(List<String> names) {
        Set<Goal> goals = EnumSet.noneOf(Goal.class);
        if (names == null) return goals;
        for (String name : names) {
            Goal goal = byName(name);
            if (goal != null) goals.add(goal); // 없어진 목표 이름은 건너뜀
        }
        return goals;
    }
}
