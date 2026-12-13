package com.example.roleparty.game;

import com.example.roleparty.party.Party;
import com.example.roleparty.util.Msg;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/** 게임 중 화면 위 막대: 내 역할 · 교대까지 남은 시간 · 목표 */
final class RoleBossBars {

    private final Map<UUID, BossBar> bars = new HashMap<>();

    void update(Iterable<Party> parties, BiFunction<Party, UUID, Set<Role>> rolesOf, int secondsLeft, int totalSeconds, Goal goal) {
        float progress = Math.clamp((float) secondsLeft / totalSeconds, 0f, 1f);
        for (Party party : parties) {
            for (Player p : party.onlineMembers()) {
                Set<Role> roles = rolesOf.apply(party, p.getUniqueId());
                Component name = Msg.mm("내 역할: " + Msg.roles(roles)
                        + " <dark_gray>|</dark_gray> <gray>교대까지 <white><t></white> <dark_gray>|</dark_gray> <yellow>목표: <white><goal>",
                        Msg.p("t", Msg.time(secondsLeft)), Msg.p("goal", goal.displayName()));
                BossBar.Color color = roles.isEmpty() ? BossBar.Color.WHITE : roles.iterator().next().barColor();
                BossBar bar = bars.computeIfAbsent(p.getUniqueId(),
                        id -> BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS));
                bar.name(name);
                bar.progress(progress);
                bar.color(color);
                p.showBossBar(bar);
            }
        }
    }

    void hideAll() {
        bars.forEach((id, bar) -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(bar);
        });
        bars.clear();
    }
}
