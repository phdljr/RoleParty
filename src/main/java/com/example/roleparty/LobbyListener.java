package com.example.roleparty;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.PortalType;

/**
 * 대기실 / 게임 월드 이동 관리
 *  - 대기실: 피해·배고픔 없음, 관리자 외 블럭 부수기/놓기 금지
 *  - 접속: 게임 중인 파티원은 게임 월드로, 나머지는 대기실로
 *  - 리스폰: 게임 중 파티원은 게임 월드(침대 또는 파티 시작 지점), 그 외 대기실
 *  - 포탈: 게임 오버월드 ↔ 게임 네더 끼리만 연결, 엔드 포탈은 막음
 */
public final class LobbyListener implements Listener {

    private static final String ADMIN = "roleparty.admin";

    private final GameManager game;
    private final PartyManager parties;

    LobbyListener(GameManager game, PartyManager parties) {
        this.game = game;
        this.parties = parties;
    }

    private boolean inGame(Player p) {
        GameManager.State s = game.state();
        return (s == GameManager.State.RUNNING || s == GameManager.State.ENDING) && parties.get(p) != null;
    }

    // ---------------------------------------------------------------- 접속 / 리스폰

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (inGame(p)) {
            // 게임 도중 다시 들어온 파티원: 게임 월드에 있으면 그대로, 아니면 파티 시작 지점으로
            if (!game.worlds().isGameWorld(p.getWorld())) {
                Party party = parties.get(p);
                if (party.spawn() != null) p.teleport(party.spawn());
            }
            return;
        }
        // 게임과 무관하거나 이미 끝난 게임 월드에 남아 있던 사람 → 대기실
        if (!game.isLobbyWorld(p.getWorld()) || game.worlds().isGameWorld(p.getWorld())) {
            game.sendToLobby(p);
        } else if (!p.hasPermission(ADMIN)) {
            p.setGameMode(game.lobbyGameMode());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (inGame(p)) {
            boolean bedInGame = (e.isBedSpawn() || e.isAnchorSpawn())
                    && game.worlds().isGameWorld(e.getRespawnLocation().getWorld());
            Party party = parties.get(p);
            if (!bedInGame && party.spawn() != null) e.setRespawnLocation(party.spawn());
            return;
        }
        e.setRespawnLocation(game.lobby());
    }

    // ---------------------------------------------------------------- 대기실 보호

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !game.isLobbyWorld(p.getWorld())) return;
        e.setCancelled(true);
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID) {
            p.teleport(game.lobby());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && game.isLobbyWorld(p.getWorld())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (game.isLobbyWorld(e.getBlock().getWorld()) && !e.getPlayer().hasPermission(ADMIN)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (game.isLobbyWorld(e.getBlock().getWorld()) && !e.getPlayer().hasPermission(ADMIN)) e.setCancelled(true);
    }

    // ---------------------------------------------------------------- 포탈

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent e) {
        World from = e.getFrom().getWorld();
        if (!game.worlds().isGameWorld(from)) return;
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) {
            Location to = netherTarget(e.getFrom());
            if (to == null) e.setCancelled(true);
            else e.setTo(to);
        } else {
            e.setCancelled(true);  // 엔드 포탈 등은 게임 범위 밖
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent e) {
        World from = e.getFrom().getWorld();
        if (!game.worlds().isGameWorld(from)) return;
        if (e.getPortalType() == PortalType.NETHER) {
            Location to = netherTarget(e.getFrom());
            if (to == null) e.setCancelled(true);
            else e.setTo(to);
        } else {
            e.setCancelled(true);
        }
    }

    /** 게임 오버월드 ↔ 게임 네더 좌표 변환 (8:1). 주변 포탈 검색/생성은 서버가 처리 */
    private Location netherTarget(Location from) {
        GameWorlds w = game.worlds();
        World target;
        double scale;
        if (from.getWorld().equals(w.overworld())) {
            target = w.nether();
            scale = 1.0 / 8.0;
        } else if (from.getWorld().equals(w.nether())) {
            target = w.overworld();
            scale = 8.0;
        } else {
            return null;
        }
        if (target == null) return null;
        double y = Math.clamp(from.getY(), target.getMinHeight() + 1, target.getMinHeight() + target.getLogicalHeight() - 2);
        return new Location(target, from.getX() * scale, y, from.getZ() * scale, from.getYaw(), from.getPitch());
    }
}
