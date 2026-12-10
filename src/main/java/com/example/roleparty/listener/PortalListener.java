package com.example.roleparty.listener;

import com.example.roleparty.world.GameWorlds;
import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** 게임 월드 포탈: 게임 오버월드 ↔ 게임 네더 끼리만 연결, 엔드 포탈은 막음 */
public final class PortalListener implements Listener {

    private final GameWorlds worlds;

    public PortalListener(GameWorlds worlds) {
        this.worlds = worlds;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent e) {
        if (!worlds.isGameWorld(e.getFrom().getWorld())) return;
        Location to = e.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                ? worlds.netherPortalTarget(e.getFrom()) : null;
        if (to == null) e.setCancelled(true);
        else e.setTo(to);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent e) {
        if (!worlds.isGameWorld(e.getFrom().getWorld())) return;
        Location to = e.getPortalType() == PortalType.NETHER ? worlds.netherPortalTarget(e.getFrom()) : null;
        if (to == null) e.setCancelled(true);
        else e.setTo(to);
    }
}
