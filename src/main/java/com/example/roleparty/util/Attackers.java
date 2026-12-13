package com.example.roleparty.util;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;

/** 공격한 플레이어 찾기 */
public final class Attackers {

    private Attackers() {}

    /** 직접 공격한 플레이어 또는 발사체(화살·눈덩이 등)를 쏜 플레이어, 아니면 null */
    public static Player of(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }
}
