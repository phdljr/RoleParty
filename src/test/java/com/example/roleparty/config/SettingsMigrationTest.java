package com.example.roleparty.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 예전 config.yml 의 대기실 위치 형식 변환 테스트 */
class SettingsMigrationTest {

    @Test
    @DisplayName("Location 객체 표시 줄만 지우고 좌표는 그대로 둠")
    void stripsLocationTag() {
        String before = """
                lobby:
                  colosseum: true
                  location:
                    ==: org.bukkit.Location
                    world_key: minecraft:roleparty_lobby
                    x: -1.0
                    y: 65.0
                """;
        String after = """
                lobby:
                  colosseum: true
                  location:
                    world_key: minecraft:roleparty_lobby
                    x: -1.0
                    y: 65.0
                """;
        assertEquals(after, Settings.stripLegacyLocationTags(before));
    }

    @Test
    @DisplayName("윈도우 줄바꿈(CRLF)도 처리, 해당 줄이 없으면 그대로")
    void crlfAndNoop() {
        assertEquals("location:\r\n  x: 1.0\r\n",
                Settings.stripLegacyLocationTags("location:\r\n  ==: org.bukkit.Location\r\n  x: 1.0\r\n"));
        assertEquals("party-size: 3\n", Settings.stripLegacyLocationTags("party-size: 3\n"));
    }

    @org.junit.jupiter.api.Test
    @org.junit.jupiter.api.DisplayName("예전 goals.enabled 목록 → 기존 10개 중 빠진 것만 꺼짐 (새 목표는 켜짐)")
    void legacyEnabledToDisabled() {
        java.util.List<String> disabled = Settings.legacyDisabled(java.util.List.of(
                "DIAMOND", "iron_golem", "ENTER_NETHER", "VILLAGER_TRADE", "CAKE", "TAME_WOLF", "IRON_ARMOR", "ENCHANT"));
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("BLAZE_ROD", "ENDER_PEARL"), disabled);
        org.junit.jupiter.api.Assertions.assertTrue(Settings.legacyDisabled(java.util.List.of(
                "DIAMOND", "IRON_GOLEM", "ENTER_NETHER", "VILLAGER_TRADE", "BLAZE_ROD", "CAKE",
                "ENDER_PEARL", "TAME_WOLF", "IRON_ARMOR", "ENCHANT")).isEmpty());
    }
}
