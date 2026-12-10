package com.example.roleparty;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.Set;

/**
 * 역할 제한.
 *  - 파괴: 블럭 부수기
 *  - 설치: 블럭 놓기, 물/용암 붓기, 불 붙이기
 *  - 엔티티: 몹 공격(발사체 포함), 엔티티 우클릭(번식·거래·탈것·가위질 등), 액자/그림 부수기
 * 그 외 행동(조합, 상자/작업대/화로 열기, 줍기, 먹기 등)은 누구나 가능.
 * 게임 중 플레이어끼리의 공격(PvP)은 모두 막는다.
 */
public final class RoleListener implements Listener {

    private final GameManager game;

    RoleListener(GameManager game) {
        this.game = game;
    }

    /** 역할이 없으면 이벤트 취소 + 페널티. @return 허용되면 true */
    private boolean require(Player player, Role role, Cancellable event) {
        Set<Role> roles = game.rolesOf(player);
        if (roles == null || roles.contains(role)) return true;
        event.setCancelled(true);
        game.penalize(player, role);
        return false;
    }

    // ---------------------------------------------------------------- 파괴

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent e) {
        require(e.getPlayer(), Role.BREAKER, e);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        require(e.getPlayer(), Role.BREAKER, e);
    }

    // ---------------------------------------------------------------- 설치

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent e) {
        require(e.getPlayer(), Role.BUILDER, e);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        require(e.getPlayer(), Role.BUILDER, e);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (e.getPlayer() == null) return;
        if (e.getCause() == BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL
                || e.getCause() == BlockIgniteEvent.IgniteCause.FIREBALL) {
            require(e.getPlayer(), Role.BUILDER, e);
        }
    }

    // ---------------------------------------------------------------- 엔티티

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getRightClicked() instanceof Player) return;
        require(e.getPlayer(), Role.ENTITY, e);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Player attacker = playerOf(e.getDamager());
        if (attacker == null) return;
        if (e.getEntity() instanceof Player) {
            // 게임 중 PvP 금지 (같은 파티·다른 파티 모두)
            if (game.isRunning()) e.setCancelled(true);
            return;
        }
        require(attacker, Role.ENTITY, e);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent e) {
        Player remover = playerOf(e.getRemover());
        if (remover != null) require(remover, Role.ENTITY, e);
    }

    /** 직접 공격한 플레이어 또는 발사체를 쏜 플레이어 */
    private static Player playerOf(Entity entity) {
        if (entity instanceof Player p) return p;
        if (entity instanceof Projectile proj) {
            ProjectileSource shooter = proj.getShooter();
            if (shooter instanceof Player p) return p;
        }
        return null;
    }
}
