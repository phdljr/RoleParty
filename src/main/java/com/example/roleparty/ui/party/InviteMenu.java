package com.example.roleparty.ui.party;

import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.ui.menu.Menu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 파티원 초대 메뉴: 파티가 없는 접속자 목록에서 클릭해 초대 (파티장용) */
final class InviteMenu extends Menu {

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final PartyMenus menus;
    private final PartyService service;
    private final PartyManager parties;
    private final Player viewer;

    InviteMenu(PartyMenus menus, PartyService service, Player viewer) {
        super(6, "<dark_gray>파티원 초대");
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
        List<Player> candidates = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.equals(viewer) && parties.get(p) == null) candidates.add(p);
        }
        candidates.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));

        List<String> info = new ArrayList<>();
        info.add("<gray>파티가 없는 접속자만 보입니다.");
        if (party != null) info.add("<gray>우리 파티 인원 <white>" + party.size() + "/" + parties.maxSize());
        if (candidates.size() > SLOTS.length) {
            info.add("<yellow>앞의 " + SLOTS.length + "명만 표시 · 나머지는 /party invite \\<이름>");
        }
        button(4, item(Material.PAPER, "<green><bold>파티원 초대", info, false), null);

        if (candidates.isEmpty()) {
            button(22, item(Material.BARRIER, "<gray>초대할 수 있는 플레이어가 없습니다", List.of(), false), null);
        }
        for (int i = 0; i < candidates.size() && i < SLOTS.length; i++) {
            Player target = candidates.get(i);
            boolean invited = party != null && parties.pendingInvite(target.getUniqueId()) == party;
            List<String> lore = new ArrayList<>();
            if (invited) lore.add("<green>✔ 초대 보냄 <gray>(수락 대기 중)");
            lore.add("");
            lore.add("<yellow>클릭</yellow> <gray>" + (invited ? "초대 다시 보내기" : "초대하기"));
            button(SLOTS[i], head(target, "<white>" + escape(target.getName()), lore, invited),
                    (p, c) -> service.invite(p, Bukkit.getPlayer(target.getUniqueId())));
        }

        button(bottom(0), item(Material.ARROW, "<yellow>파티 메뉴로 돌아가기", List.of(), false),
                (p, c) -> menus.openPartyLater(p));
        button(bottom(4), item(Material.BARRIER, "<red>닫기", List.of(), false), (p, c) -> p.closeInventory());
    }
}
