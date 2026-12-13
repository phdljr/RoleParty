package com.example.roleparty.ui.party;

import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.ui.menu.Menu;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 전체 파티 목록 (누구나 사용). 초대받은 파티는 클릭해서 바로 수락 */
final class PartyListMenu extends Menu {

    private static final int[] SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    /** 파티 색 → 깃발 색 */
    private static final Map<NamedTextColor, Material> BANNERS = Map.of(
            NamedTextColor.GOLD, Material.ORANGE_BANNER,
            NamedTextColor.AQUA, Material.LIGHT_BLUE_BANNER,
            NamedTextColor.LIGHT_PURPLE, Material.MAGENTA_BANNER,
            NamedTextColor.YELLOW, Material.YELLOW_BANNER,
            NamedTextColor.GREEN, Material.LIME_BANNER,
            NamedTextColor.BLUE, Material.BLUE_BANNER,
            NamedTextColor.RED, Material.RED_BANNER,
            NamedTextColor.DARK_AQUA, Material.CYAN_BANNER,
            NamedTextColor.DARK_PURPLE, Material.PURPLE_BANNER,
            NamedTextColor.DARK_GREEN, Material.GREEN_BANNER);

    private final PartyMenus menus;
    private final PartyService service;
    private final PartyManager parties;
    private final Player viewer;

    PartyListMenu(PartyMenus menus, PartyService service, Player viewer) {
        super(6, "<dark_gray>파티 목록");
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
        List<Party> list = parties.parties();
        Party mine = parties.get(viewer);
        Party invitedBy = parties.pendingInvite(viewer.getUniqueId());

        long noParty = Bukkit.getOnlinePlayers().stream().filter(p -> parties.get(p) == null).count();
        button(4, item(Material.WHITE_BANNER, "<gold><bold>파티 목록", List.of(
                "<gray>파티 <white>" + list.size() + "</white>개 · 파티 없는 접속자 <white>" + noParty + "</white>명",
                "<gray>초대받은 파티는 클릭해서 바로 수락",
                service.canEdit() && menus.playerStart().enabled() ? menus.playerStart().status() : ""), false), null);

        if (list.isEmpty()) {
            button(22, item(Material.BARRIER, "<gray>아직 파티가 없습니다", List.of(), false), null);
        }
        for (int i = 0; i < list.size() && i < SLOTS.length; i++) {
            Party party = list.get(i);
            boolean isMine = party == mine;
            boolean invited = mine == null && party == invitedBy;

            List<String> lore = new ArrayList<>();
            if (isMine) lore.add("<aqua>◀ 내 파티");
            if (menus.isEliminated(party)) lore.add("<red>탈락 (파티원이 모두 나갔음)");
            if (service.canEdit() && menus.playerStart().enabled()) {
                lore.add(menus.playerStart().isReady(party) ? "<green>✔ 준비 완료" : "<gray>준비 전");
            }
            lore.add("<gray>인원 <white>" + party.size() + "/" + parties.maxSize()
                    + (party.size() >= parties.maxSize() ? " <red>(가득 참)" : ""));
            lore.add("");
            for (UUID id : party.members()) lore.add(memberLine(party, id));
            if (invited) {
                lore.add("");
                lore.add("<green>✉ 초대받음 · <yellow>클릭</yellow> <green>수락");
            }
            Material banner = BANNERS.getOrDefault(party.color(), Material.WHITE_BANNER);
            button(SLOTS[i], item(banner, "<bold>" + party.tagMini() + " " + party.paint(escape(party.name())), lore,
                    isMine || invited), invited ? (p, c) -> service.accept(p) : null);
        }

        button(bottom(0), item(Material.ARROW, "<yellow>파티 메뉴로 돌아가기", List.of(), false),
                (p, c) -> menus.openPartyLater(p));
        button(bottom(4), item(Material.BARRIER, "<red>닫기", List.of(), false), (p, c) -> p.closeInventory());
    }

    private String memberLine(Party party, UUID id) {
        String name = escape(PartyService.memberName(party, id));
        String star = id.equals(party.leader()) ? " <gold>★</gold>" : "";
        String role = menus.roleOf(party, id, viewer);
        String roleText = role == null ? "" : " <dark_gray>[</dark_gray>" + role + "<dark_gray>]</dark_gray>";
        if (party.isDummy(id)) return "<gray>○ " + name + " <dark_gray>(더미)</dark_gray>" + roleText;
        boolean online = Bukkit.getOfflinePlayer(id).isOnline();
        return (online ? "<green>● <white>" + name + "</white></green>" : "<dark_gray>● " + name + "</dark_gray>") + star + roleText;
    }
}
