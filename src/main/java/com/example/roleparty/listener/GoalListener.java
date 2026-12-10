package com.example.roleparty.listener;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.Goal;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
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

    public GoalListener(GameManager game, PartyManager parties) {
        this.game = game;
        this.parties = parties;
    }

    private boolean active(Goal goal) {
        return game.isRunning() && game.goal() == goal;
    }

    /** 파티원이면 우승 처리 */
    private void achieve(Player player) {
        Party party = parties.get(player);
        if (party != null) game.win(party, player);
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
        if (nearest != null) achieve(nearest);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChangeWorld(PlayerChangedWorldEvent e) {
        World world = e.getPlayer().getWorld();
        if (active(Goal.ENTER_NETHER) && world.getEnvironment() == World.Environment.NETHER
                && game.worlds().isGameWorld(world)) {
            achieve(e.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent e) {
        if (active(Goal.VILLAGER_TRADE)) achieve(e.getPlayer());
    }
}
