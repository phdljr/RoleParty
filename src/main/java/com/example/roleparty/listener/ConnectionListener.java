package com.example.roleparty.listener;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.party.PartyService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * 접속 / 퇴장
 *  - 게임 중인 파티원: 나가면 역할 재배정·탈락 대기, 다시 들어오면 게임 월드로 복귀 ({@link GameManager})
 *  - 대기 중: 파티장이 나가면 접속 중인 파티원에게 파티장을 넘김 ({@link PartyService})
 *  - 그 외: 대기실로
 */
public final class ConnectionListener implements Listener {

    private final Plugin plugin;
    private final GameManager game;
    private final LobbyService lobby;
    private final PartyService partyService;

    public ConnectionListener(Plugin plugin, GameManager game, PartyService partyService) {
        this.plugin = plugin;
        this.game = game;
        this.lobby = game.lobby();
        this.partyService = partyService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (game.isPlaying(p)) {
            game.handleJoin(p);
        } else if (!lobby.isLobbyWorld(p.getWorld()) || game.worlds().isGameWorld(p.getWorld())) {
            // 게임과 무관하거나, 끝난 게임 월드·탈락한 게임에 남아 있던 사람 → 대기실 (초기화)
            lobby.send(p);
        } else {
            lobby.applyGameMode(p);
            if (!lobby.isInsideArea(p.getLocation())) p.teleport(lobby.location());
        }
        partyService.refresh();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        game.handleQuit(p);
        partyService.handleQuit(p);
        // 열린 파티 메뉴의 접속 표시는 퇴장이 끝난 뒤 갱신
        plugin.getServer().getScheduler().runTask(plugin, partyService::refresh);
    }
}
