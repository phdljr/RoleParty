package com.example.roleparty.command;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.PlayerStart;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.ui.party.PartyMenus;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.Permissions;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * /party            : 파티 메뉴 열기
 * /party create | invite <플레이어> | accept | leave | kick <파티원> | leader <파티원> | ready | list | roles | help
 */
public final class PartyCommand extends SubcommandCommand {

    private final PartyService service;
    private final PartyManager parties;
    private final PartyMenus menus;
    private final GameManager game;
    private final PlayerStart playerStart;

    public PartyCommand(PartyService service, PartyMenus menus, GameManager game, PlayerStart playerStart) {
        super("party");
        this.service = service;
        this.parties = service.parties();
        this.menus = menus;
        this.game = game;
        this.playerStart = playerStart;

        playerSub("create", "", (p, args) -> service.create(p));
        playerSub("invite", "<플레이어>", this::invite,
                args -> args.length == 1
                        ? startingWith(args[0], Bukkit.getOnlinePlayers().stream().map(Player::getName))
                        : List.of());
        playerSub("accept", "", (p, args) -> service.accept(p));
        playerSub("leave", "", (p, args) -> service.leave(p));
        playerSub("kick", "<파티원>", (p, args) -> withMember(p, args, service::kick), this::suggestMembers);
        playerSub("leader", "<파티원>", (p, args) -> withMember(p, args, service::transferLeader), this::suggestMembers);
        playerSub("menu", "", (p, args) -> menus.openParty(p));
        // 플레이어는 목록 메뉴, 콘솔은 채팅 목록
        sub("list", "", (sender, args) -> {
            if (sender instanceof Player player) menus.openList(player);
            else list(sender);
        });
        playerSub("ready", "", (p, args) -> playerStart.toggle(p));
        sub("roles", "", (sender, args) -> roles(sender));
        sub("help", "", (sender, args) -> help(sender));
    }

    @Override
    protected void noArgs(CommandSender sender) {
        if (sender instanceof Player player) menus.openParty(player);
        else help(sender);
    }

    private void invite(Player player, String[] args) {
        if (args.length < 1) {
            Msg.send(player, "<red>사용법: /party invite \\<플레이어>");
            return;
        }
        service.invite(player, Bukkit.getPlayerExact(args[0]));
    }

    @FunctionalInterface
    private interface MemberAction {
        boolean run(Player leader, UUID member);
    }

    /** 이름(더미 포함)으로 우리 파티원을 찾아 실행 */
    private void withMember(Player player, String[] args, MemberAction action) {
        if (args.length < 1) {
            Msg.send(player, "<red>파티원 이름을 입력하세요.");
            return;
        }
        Party party = parties.get(player);
        UUID target = party == null ? null : party.members().stream()
                .filter(id -> PartyService.memberName(party, id).equalsIgnoreCase(args[0]))
                .findFirst().orElse(null);
        if (target == null) {
            Msg.send(player, "<red>우리 파티에 <name>님이 없습니다.", Msg.p("name", args[0]));
            return;
        }
        action.run(player, target);
    }

    private List<String> suggestMembers(String[] args) {
        // 자동완성은 실행자를 모르므로 모든 파티원 이름을 후보로
        if (args.length != 1) return List.of();
        return startingWith(args[0], parties.parties().stream()
                .flatMap(party -> party.members().stream().map(id -> PartyService.memberName(party, id))));
    }

    private void list(CommandSender sender) {
        if (parties.parties().isEmpty()) {
            Msg.send(sender, "<gray>파티가 없습니다.");
            return;
        }
        for (Party party : parties.parties()) {
            String names = party.members().stream().map(id -> PartyService.memberLabel(party, id))
                    .collect(Collectors.joining(", "));
            Msg.send(sender, party.tagMini() + " " + party.paint("<party>") + " <gray>(<n>/<max>)</gray> <white><names>",
                    Msg.p("party", party.name()), Msg.p("n", party.size()),
                    Msg.p("max", parties.maxSize()), Msg.p("names", names));
        }
    }

    /** 게임 중 파티별 역할 담당자 (설정에 따라 내 파티만 / 모든 파티, 관리자·콘솔은 항상 전부) */
    private void roles(CommandSender sender) {
        if (!game.isRunning()) {
            Msg.send(sender, "<gray>게임 중에만 역할이 정해집니다.");
            return;
        }
        Party mine = sender instanceof Player p ? parties.get(p) : null;
        boolean seeAll = !(sender instanceof Player) || sender.hasPermission(Permissions.ADMIN);
        int shown = 0;
        Msg.send(sender, "<gold>역할 담당 <gray>(다음 교대까지 <white><t></white>)",
                Msg.p("t", Msg.time(game.secondsUntilRotate())));
        for (Party party : parties.parties()) {
            if (!seeAll && !game.rolesVisible(party, mine)) continue;
            String summary = game.roleSummary(party);
            Msg.send(sender, party.tagMini() + " " + party.paint("<party>") + " <summary>",
                    Msg.p("party", party.name()),
                    Msg.pm("summary", summary != null ? summary : "<red>탈락</red>"));
            shown++;
        }
        if (shown == 0) Msg.send(sender, "<gray>볼 수 있는 파티가 없습니다.");
    }
}
