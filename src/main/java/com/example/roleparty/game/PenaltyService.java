package com.example.roleparty.game;

import com.example.roleparty.config.Settings;
import com.example.roleparty.util.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 역할 밖 행동 페널티: 쿨타임 내 중복 무시, min-health 아래로는 깎지 않음 */
public final class PenaltyService {

    private final Settings settings;
    private final Map<UUID, Long> lastPenalty = new HashMap<>();

    public PenaltyService(Settings settings) {
        this.settings = settings;
    }

    public void penalize(Player p, Role required, Set<Role> current) {
        long now = System.currentTimeMillis();
        Long last = lastPenalty.get(p.getUniqueId());
        if (last != null && now - last < settings.penaltyCooldownMs()) return;
        lastPenalty.put(p.getUniqueId(), now);

        double minHealth = settings.penaltyMinHealth();
        double health = p.getHealth();
        if (health > minHealth) {
            p.setHealth(Math.max(minHealth, health - settings.penaltyDamage()));
            p.playHurtAnimation(0f);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 1f);
        p.sendActionBar(Msg.mm("<red>✖ 역할 위반!</red> <gray>이 행동은 <role> 담당 · 내 역할: <mine>",
                Msg.pm("role", required.mini()), Msg.pm("mine", Msg.roles(current))));
    }

    public void reset() {
        lastPenalty.clear();
    }
}
