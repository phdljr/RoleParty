package com.example.roleparty.ui.party;

import com.example.roleparty.game.PlayerStart;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.ui.menu.Menu;
import com.example.roleparty.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 내 파티 메뉴 (누구나 사용)
 *  - 파티 없음: 파티 만들기, 받은 초대 수락
 *  - 파티 있음: 파티원 목록, (파티장) 초대·강퇴·파티장 넘기기, 파티 채팅 모드, 파티 나가기
 */
final class PartyMenu extends Menu {

    /** 파티원 자리 (3번째 줄 가운데부터) */
    private static final int[] MEMBER_SLOTS = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

    private final PartyMenus menus;
    private final PartyService service;
    private final PartyManager parties;
    private final Player viewer;

    PartyMenu(PartyMenus menus, PartyService service, Player viewer) {
        super(6, "<dark_gray>파티");
        this.menus = menus;
        this.service = service;
        this.parties = service.parties();
        this.viewer = viewer;
    }

    @Override
    protected String permission() {
        return null;
    }

    @Override
    protected void draw() {
        Party party = parties.get(viewer);
        if (party == null) drawNoParty();
        else drawParty(party);
        button(bottom(0), item(Material.WHITE_BANNER, "<yellow>전체 파티 목록", List.of(
                "<gray>지금 있는 모든 파티와 파티원 보기"), false), (p, c) -> menus.openListLater(p));
        button(bottom(4), item(Material.BARRIER, "<red>닫기", List.of(), false), (p, c) -> p.closeInventory());
    }

    // ------------------------------------------------------------------ 파티 없음

    private void drawNoParty() {
        button(4, item(Material.WHITE_BANNER, "<gold><bold>파티", List.of(
                "<gray>아직 파티가 없습니다.",
                "<gray>파티를 만들거나 받은 초대를 수락하세요."), false), null);

        button(21, item(Material.CRAFTING_TABLE, "<green>파티 만들기", List.of(
                "<gray>내가 파티장이 됩니다", "", "<yellow>클릭</yellow> <gray>만들기"), false),
                (p, c) -> service.create(p));

        Party invite = parties.pendingInvite(viewer.getUniqueId());
        if (invite != null) {
            button(23, item(Material.WRITABLE_BOOK, "<yellow>받은 초대: " + invite.paint(escape(invite.name())), List.of(
                    "<gray>인원 <white>" + invite.size() + "/" + parties.maxSize(),
                    "", "<yellow>클릭</yellow> <gray>수락"), true),
                    (p, c) -> service.accept(p));
        } else {
            button(23, item(Material.BOOK, "<gray>받은 초대 없음", List.of(
                    "<gray>파티장에게 초대를 요청하세요."), false), null);
        }
    }

    // ------------------------------------------------------------------ 파티 있음

    private void drawParty(Party party) {
        boolean leader = party.leader().equals(viewer.getUniqueId());
        List<String> info = new ArrayList<>();
        info.add("<gray>인원 <white>" + party.size() + "/" + parties.maxSize());
        info.add("<gray>파티장 <white>" + escape(PartyService.memberName(party, party.leader())));
        if (!service.canEdit()) info.add("<red>게임 중에는 파티를 바꿀 수 없습니다.");
        if (leader) {
            info.add("");
            info.add("<gray>파티원 <red>Shift+좌클릭</red> 강퇴, <gold>우클릭</gold> 파티장 넘기기");
        }
        button(4, item(Material.WHITE_BANNER, "<bold>" + party.tagMini() + " " + party.paint(escape(party.name())), info, false), null);

        List<UUID> members = party.members();
        int max = Math.min(parties.maxSize(), MEMBER_SLOTS.length);
        for (int i = 0; i < max; i++) {
            int slot = MEMBER_SLOTS[i];
            if (i < members.size()) {
                UUID id = members.get(i);
                button(slot, memberItem(party, id, leader), (p, c) -> memberClicked(p, id, c));
            } else if (leader) {
                button(slot, item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<gray>빈 자리",
                        List.of("<yellow>클릭</yellow> <gray>초대하기"), false), (p, c) -> menus.openInviteLater(p));
            } else {
                button(slot, item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<gray>빈 자리", List.of(), false), null);
            }
        }

        drawReady(party, leader);

        if (leader) {
            button(bottom(2), item(Material.PAPER, "<green>파티원 초대", List.of(
                    "<gray>접속 중인 플레이어 목록에서 고르기"), false), (p, c) -> menus.openInviteLater(p));
        }
        boolean chatOn = menus.isPartyChat(viewer);
        button(bottom(6), item(Material.OAK_SIGN, "<aqua>파티 채팅 모드: " + (chatOn ? "<green>ON" : "<red>OFF"), List.of(
                "<gray>켜면 일반 채팅이 파티원에게만 갑니다",
                "<gray>전체 채팅은 맨 앞에 !", "", "<yellow>클릭</yellow> <gray>전환"), chatOn),
                (p, c) -> menus.togglePartyChat(p));
        button(bottom(8), item(Material.IRON_DOOR, "<red>파티 나가기", List.of(
                leader ? "<gray>다른 파티원이 있으면 파티장이 넘어갑니다" : "<gray>파티에서 나갑니다",
                "", "<red>Shift+좌클릭</red> <gray>나가기 (실수 방지)"), false),
                (p, c) -> {
                    if (c == ClickType.SHIFT_LEFT) service.leave(p);
                    else p.sendActionBar(Msg.mm("<yellow>나가려면 Shift+좌클릭 하세요."));
                });
    }

    /** 게임 준비 버튼 (플레이어 시작이 켜져 있고 대기 중일 때) */
    private void drawReady(Party party, boolean leader) {
        PlayerStart start = menus.playerStart();
        if (!start.enabled() || !service.canEdit()) return;
        boolean ready = start.isReady(party);
        List<String> lore = new ArrayList<>();
        lore.add(ready ? "<green>✔ 우리 파티는 준비 완료" : "<gray>아직 준비하지 않았습니다");
        lore.add(start.status());
        lore.add("<gray>모든 파티가 준비되면 자동으로 시작합니다.");
        lore.add("<dark_gray>파티원이 들어오거나 나가면 준비가 풀립니다.");
        lore.add("");
        lore.add(leader ? "<yellow>클릭</yellow> <gray>" + (ready ? "준비 해제" : "준비하기")
                : "<gray>준비는 파티장만 할 수 있습니다");
        button(40, item(ready ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE,
                ready ? "<green><bold>준비 완료" : "<yellow><bold>게임 준비", lore, ready),
                leader ? (p, c) -> start.toggle(p) : null);
    }

    private ItemStack memberItem(Party party, UUID id, boolean viewerIsLeader) {
        boolean dummy = party.isDummy(id);
        boolean isLeader = id.equals(party.leader());
        boolean self = id.equals(viewer.getUniqueId());
        String name = escape(PartyService.memberName(party, id));

        List<String> lore = new ArrayList<>();
        if (isLeader) lore.add("<gold>★ 파티장");
        if (dummy) {
            lore.add("<gray>더미 (테스트용 가상 파티원)");
        } else {
            OfflinePlayer op = Bukkit.getOfflinePlayer(id);
            lore.add(op.isOnline() ? "<green>● 접속 중" : "<dark_gray>● 오프라인");
        }
        String role = menus.roleOf(party, id, viewer);
        if (role != null) lore.add("<gray>지금 역할: " + role);
        if (self) lore.add("<aqua>나");
        if (viewerIsLeader && !self) {
            lore.add("");
            lore.add("<red>Shift+좌클릭</red> <gray>강퇴");
            if (!dummy) lore.add("<gold>우클릭</gold> <gray>파티장 넘기기");
        }
        String title = (isLeader ? "<gold>" : "<white>") + name;
        return dummy ? item(Material.SKELETON_SKULL, title, lore, false)
                : head(Bukkit.getOfflinePlayer(id), title, lore, isLeader);
    }

    private void memberClicked(Player player, UUID member, ClickType click) {
        Party party = parties.get(player);
        if (party == null || !party.leader().equals(player.getUniqueId()) || member.equals(player.getUniqueId())) return;
        if (click == ClickType.SHIFT_LEFT) {
            service.kick(player, member);
        } else if (click == ClickType.RIGHT) {
            service.transferLeader(player, member);
        } else if (click == ClickType.LEFT) {
            player.sendActionBar(Msg.mm("<gray>강퇴: <red>Shift+좌클릭</red> · 파티장 넘기기: <gold>우클릭"));
        }
    }
}
