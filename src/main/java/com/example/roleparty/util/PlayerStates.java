package com.example.roleparty.util;

import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

/** 플레이어 상태 초기화 (게임 시작·대기실 귀환 공용) */
public final class PlayerStates {

    private PlayerStates() {}

    /** 인벤토리·엔더상자·체력·배고픔·경험치·효과를 비우고 게임모드 지정 */
    public static void reset(Player p, GameMode mode) {
        p.getInventory().clear();
        p.getEnderChest().clear();
        p.setGameMode(mode);
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(max != null ? max.getValue() : 20.0);
        p.setFoodLevel(20);
        p.setSaturation(5f);
        p.setExp(0f);
        p.setLevel(0);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        for (PotionEffect effect : p.getActivePotionEffects()) p.removePotionEffect(effect.getType());
    }
}
