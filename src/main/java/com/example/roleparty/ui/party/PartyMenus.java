package com.example.roleparty.ui.party;

import com.example.roleparty.chat.PartyChat;
import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.PlayerStart;
import com.example.roleparty.game.Role;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Set;
import java.util.UUID;

/** 플레이어용 파티 메뉴 열기 (/party) */
public final class PartyMenus {

    private final Plugin plugin;
    private final PartyService service;
    private final PartyChat chat;
    private final GameManager game;
    private final PlayerStart playerStart;

    public PartyMenus(Plugin plugin, PartyService service, PartyChat chat, GameManager game, PlayerStart playerStart) {
        this.plugin = plugin;
        this.service = service;
        this.chat = chat;
        this.game = game;
        this.playerStart = playerStart;
    }

    /**
     * 메뉴 설명에 넣을 파티원의 현재 역할 (MiniMessage).
     * 게임 중이 아니거나, 볼 수 없거나(다른 파티·비공개 설정), 접속이 끊긴 파티원이면 null.
     * 역할이 없는 파티원은 '지원'.
     */
    String roleOf(Party party, UUID member, Player viewer) {
        if (!game.isRunning() || game.isEliminated(party)
                || !game.rolesVisible(party, service.parties().get(viewer))) return null;
        if (!party.isDummy(member) && Bukkit.getPlayer(member) == null) return null;
        Set<Role> roles = game.rolesOf(party, member);
        return Msg.roles(roles);
    }

    PlayerStart playerStart() {
        return playerStart;
    }

    boolean isEliminated(Party party) {
        return game.isEliminated(party);
    }

    public void openParty(Player player) {
        new PartyMenu(this, service, player).open(player);
    }

    public void openInvite(Player player) {
        new InviteMenu(this, service, player).open(player);
    }

    public void openList(Player player) {
        new PartyListMenu(this, service, player).open(player);
    }

    void openListLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> openList(player));
    }

    // 클릭 처리 중에 다른 창을 바로 열면 안 되므로 다음 틱에 연다
    void openPartyLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> openParty(player));
    }

    void openInviteLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> openInvite(player));
    }

    boolean isPartyChat(Player player) {
        return chat.isPartyMode(player);
    }

    void togglePartyChat(Player player) {
        if (chat.toggleMode(player)) {
            Msg.send(player, "<yellow>파티 채팅 모드 <green>ON</green> <gray>- 일반 채팅이 파티원에게만 갑니다. 전체 채팅은 맨 앞에 <white>!</white>");
        } else {
            Msg.send(player, "<yellow>파티 채팅 모드 <red>OFF</red> <gray>- 일반 채팅은 전체에게 보입니다.");
        }
    }
}
