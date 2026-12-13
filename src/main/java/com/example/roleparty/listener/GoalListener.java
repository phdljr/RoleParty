package com.example.roleparty.listener;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.Goal;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import io.papermc.paper.event.player.PlayerTradeEvent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;

/**
 * 이벤트로 판정하는 목표 (골렘 만들기·네더·거래·길들이기·마법부여·번식·낚시).
 * 아이템 보유·장비·위치 같은 상태 목표는 GameManager 가 매초 확인한다.
 */
public final class GoalListener implements Listener {

    /** 골렘을 만든 사람으로 인정하는 거리 */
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

    /** 게임 중인 파티원이면 우승 처리 */
    private void achieve(Player player) {
        if (player == null || !game.isPlaying(player)) return;
        Party party = parties.get(player);
        if (party != null) game.win(party, player);
    }

    // ---------------------------------------------------------------- 골렘

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGolem(CreatureSpawnEvent e) {
        Goal goal = switch (e.getSpawnReason()) {
            case BUILD_IRONGOLEM -> Goal.IRON_GOLEM;
            case BUILD_SNOWMAN -> Goal.SNOW_GOLEM;
            default -> null;
        };
        if (goal != null && active(goal)) achieve(nearestPartyMember(e.getLocation()));
    }

    /** 골렘 위치에서 가장 가까운 파티원 = 호박을 올린 사람 */
    private Player nearestPartyMember(Location at) {
        Player nearest = null;
        double best = GOLEM_RADIUS * GOLEM_RADIUS;
        for (Player p : at.getNearbyPlayers(GOLEM_RADIUS)) {
            if (parties.get(p) == null) continue;
            double d = p.getLocation().distanceSquared(at);
            if (d <= best) {
                best = d;
                nearest = p;
            }
        }
        return nearest;
    }

    // ---------------------------------------------------------------- 이동·거래·마법부여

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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        if (active(Goal.ENCHANT)) achieve(e.getEnchanter());
    }

    // ---------------------------------------------------------------- 동물

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTame(EntityTameEvent e) {
        if (!(e.getOwner() instanceof Player p)) return;
        Goal goal = switch (e.getEntity()) {
            case Wolf ignored -> Goal.TAME_WOLF;
            case Cat ignored -> Goal.TAME_CAT;
            case AbstractHorse ignored -> Goal.TAME_HORSE; // 말·당나귀·노새·라마
            default -> null;
        };
        if (goal != null && active(goal)) achieve(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent e) {
        if (active(Goal.BREED_ANIMALS) && e.getBreeder() instanceof Player p) achieve(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (active(Goal.CATCH_FISH) && e.getState() == PlayerFishEvent.State.CAUGHT_FISH) achieve(e.getPlayer());
    }
}
