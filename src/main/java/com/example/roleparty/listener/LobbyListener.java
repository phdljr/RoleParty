package com.example.roleparty.listener;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Attackers;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.Permissions;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * 대기실 / 리스폰
 *  - 대기실: 피해·배고픔 없음 (lobby.pvp 를 켜면 플레이어끼리 공격만 허용), 관리자 외 블럭 부수기/놓기 금지, 콜로세움 밖으로 이동 불가
 *  - 접속·퇴장 처리는 ConnectionListener
 *  - 리스폰: 게임 중 파티원은 게임 월드(침대 또는 파티 시작 지점), 그 외 대기실
 */
public final class LobbyListener implements Listener {

    private final GameManager game;
    private final LobbyService lobby;
    private final PartyManager parties;

    public LobbyListener(GameManager game, PartyManager parties) {
        this.game = game;
        this.lobby = game.lobby();
        this.parties = parties;
    }

    // ---------------------------------------------------------------- 접속 / 리스폰

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (!game.isPlaying(p)) {
            e.setRespawnLocation(lobby.location());
            return;
        }
        boolean bedInGame = (e.isBedSpawn() || e.isAnchorSpawn())
                && game.worlds().isGameWorld(e.getRespawnLocation().getWorld());
        Party party = parties.get(p);
        if (!bedInGame && party.spawn() != null) e.setRespawnLocation(party.spawn());
    }

    // ---------------------------------------------------------------- 대기실 보호

    private boolean inLobby(World world) {
        return lobby.isLobbyWorld(world);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !inLobby(p.getWorld())) return;
        // 대기실 PvP 가 켜져 있으면 다른 플레이어의 공격(발사체 포함)만 허용, 낙하·공허 등 다른 피해는 계속 없음
        if (lobby.pvpEnabled() && e instanceof EntityDamageByEntityEvent byEntity) {
            Player attacker = Attackers.of(byEntity.getDamager());
            if (attacker != null && !attacker.equals(p)) return;
        }
        e.setCancelled(true);
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID) p.teleport(lobby.location());
    }

    /** 대기실에서 죽으면 아이템·경험치를 떨어뜨리지 않음 (부활은 onRespawn 에서 대기실로) */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        if (!inLobby(e.getPlayer().getWorld())) return;
        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setKeepLevel(true);
        e.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && inLobby(p.getWorld())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { protectBlocks(e.getPlayer(), e.getBlock().getWorld(), e); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { protectBlocks(e.getPlayer(), e.getBlock().getWorld(), e); }

    private void protectBlocks(Player p, World world, Cancellable e) {
        if (inLobby(world) && !p.hasPermission(Permissions.ADMIN)) e.setCancelled(true);
    }

    // ---------------------------------------------------------------- 콜로세움 밖으로 못 나감

    /** 관리자가 크리에이티브/관전 모드일 때만 자유 이동 (대기실 꾸미기용) */
    private static boolean bypass(Player p) {
        return p.hasPermission(Permissions.ADMIN)
                && (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!e.hasChangedBlock()) return;
        Player p = e.getPlayer();
        if (!inLobby(p.getWorld()) || bypass(p) || lobby.isInsideArea(e.getTo())) return;

        if (lobby.isInsideArea(e.getFrom())) {
            Location back = e.getFrom().clone();
            back.setYaw(e.getTo().getYaw());
            back.setPitch(e.getTo().getPitch());
            e.setTo(back);
        } else {
            e.setTo(lobby.location());
        }
        p.sendActionBar(Msg.mm("<red>콜로세움 밖으로는 나갈 수 없습니다."));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        // 엔더진주·후렴과 등으로 대기실 밖으로 나가는 것 방지 (플러그인/명령어 이동은 허용)
        PlayerTeleportEvent.TeleportCause cause = e.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.PLUGIN || cause == PlayerTeleportEvent.TeleportCause.COMMAND) return;
        Location to = e.getTo();
        if (inLobby(to.getWorld()) && !bypass(e.getPlayer()) && !lobby.isInsideArea(to)) e.setCancelled(true);
    }
}
