package com.example.roleparty;

import io.papermc.paper.event.player.PlayerTradeEvent;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;

/**
 * 이벤트로 판정하는 목표 (철골렘·네더·거래).
 * 다이아몬드·블레이즈 막대는 GameManager 가 매초 인벤토리를 확인한다.
 */
public final class GoalListener implements Listener {

    /** 철골렘을 만든 사람으로 인정하는 거리 */
    private static final double GOLEM_RADIUS = 8.0;

    private final GameManager game;
    private final PartyManager parties;

    GoalListener(GameManager game, PartyManager parties) {
        this.game = game;
        this.parties = parties;
    }

    private boolean active(Goal goal) {
        return game.isRunning() && game.goal() == goal;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGolem(CreatureSpawnEvent e) {
        if (!active(Goal.IRON_GOLEM) || e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BUILD_IRONGOLEM) return;
        // 골렘 위치에서 가장 가까운 파티원 = 호박을 올린 사람
        Player nearest = null;
        double best = GOLEM_RADIUS * GOLEM_RADIUS;
        for (Player p : e.getLocation().getNearbyPlayers(GOLEM_RADIUS)) {
            if (parties.get(p) == null) continue;
            double d = p.getLocation().distanceSquared(e.getLocation());
            if (d <= best) {
                best = d;
                nearest = p;
            }
        }
        if (nearest != null) game.win(parties.get(nearest), nearest);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangeWorld(PlayerChangedWorldEvent e) {
        if (!active(Goal.ENTER_NETHER)) return;
        Player p = e.getPlayer();
        Party party = parties.get(p);
        if (party != null && p.getWorld().getEnvironment() == World.Environment.NETHER
                && game.worlds().isGameWorld(p.getWorld())) {
            game.win(party, p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent e) {
        if (!active(Goal.VILLAGER_TRADE)) return;
        Party party = parties.get(e.getPlayer());
        if (party != null) game.win(party, e.getPlayer());
    }
}
