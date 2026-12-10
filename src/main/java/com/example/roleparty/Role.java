package com.example.roleparty;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.NamedTextColor;

/** 파티 내 역할. 이 표에 없는 행동(조합, 상자 열기, 줍기, 먹기 등)은 누구나 가능. */
public enum Role {
    BREAKER("파괴", "블럭 부수기", NamedTextColor.RED, BossBar.Color.RED),
    BUILDER("설치", "블럭 놓기 · 물/용암 붓기 · 불 붙이기", NamedTextColor.GREEN, BossBar.Color.GREEN),
    ENTITY("엔티티", "몹 공격 · 번식 · 주민 거래 · 탈것", NamedTextColor.AQUA, BossBar.Color.BLUE);

    private final String displayName;
    private final String description;
    private final NamedTextColor color;
    private final BossBar.Color barColor;

    Role(String displayName, String description, NamedTextColor color, BossBar.Color barColor) {
        this.displayName = displayName;
        this.description = description;
        this.color = color;
        this.barColor = barColor;
    }

    public String displayName() { return displayName; }
    public String description() { return description; }
    public NamedTextColor color() { return color; }
    public BossBar.Color barColor() { return barColor; }

    /** MiniMessage 형식의 색 입힌 이름, 예: <red>파괴</red> */
    public String mini() {
        String c = NamedTextColor.NAMES.key(color);
        return "<" + c + ">" + displayName + "</" + c + ">";
    }
}
