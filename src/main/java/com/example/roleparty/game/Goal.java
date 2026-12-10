package com.example.roleparty.game;

import org.bukkit.Material;

/** 파티 목표. 게임마다 1개를 뽑아 모든 파티에 똑같이 부여한다. */
public enum Goal {
    DIAMOND("다이아몬드 얻기", "파티원 누구든 인벤토리에 다이아몬드 1개", Material.DIAMOND),
    IRON_GOLEM("철골렘 만들기", "파티원이 철 블럭 + 호박으로 철골렘 소환", null),
    ENTER_NETHER("네더 입장", "네더 포탈을 만들어 파티원 1명이 네더에 들어가기", null),
    VILLAGER_TRADE("주민과 거래", "파티원이 주민(또는 떠돌이 상인)과 거래 1회", null),
    BLAZE_ROD("블레이즈 막대 얻기", "파티원 누구든 인벤토리에 블레이즈 막대 1개", Material.BLAZE_ROD);

    private final String displayName;
    private final String description;
    /** 인벤토리 보유로 판정하는 목표의 아이템 (아니면 null) */
    private final Material inventoryItem;

    Goal(String displayName, String description, Material inventoryItem) {
        this.displayName = displayName;
        this.description = description;
        this.inventoryItem = inventoryItem;
    }

    public String displayName() { return displayName; }
    public String description() { return description; }
    public Material inventoryItem() { return inventoryItem; }
}
