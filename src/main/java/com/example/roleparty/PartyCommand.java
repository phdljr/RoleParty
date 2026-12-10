package com.example.roleparty;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** /party create | invite <플레이어> | accept | leave | list */
public final class PartyCommand implements BasicCommand {

    private static final List<String> SUBS = List.of("create", "invite", "accept", "leave", "list");

    private final PartyManager parties;
    private final GameManager game;

    PartyCommand(PartyManager parties, GameManager game) {
        this.parties = parties;
        this.game = game;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        if (!(source.getExecutor() instanceof Player player)) {
            Msg.send(source.getSender(), "<red>플레이어만 사용할 수 있습니다.");
            return;
        }
        String sub = args.length > 0 ? args[0].toLowerCase() : "help";
        if (!sub.equals("list") && !sub.equals("help") && game.state() != GameManager.State.LOBBY) {
            Msg.send(player, "<red>게임 중에는 파티를 바꿀 수 없습니다.");
            return;
        }

        switch (sub) {
            case "create" -> {
                if (parties.get(player) != null) {
                    Msg.send(player, "<red>이미 파티에 속해 있습니다. <white>/party leave</white> 후 다시 시도하세요.");
                    return;
                }
                Party party = parties.create(player);
                Msg.send(player, "<green><party>를 만들었습니다. <white>/party invite <이름></white> 으로 초대하세요.",
                        Msg.p("party", party.name()));
            }
            case "invite" -> {
                Party party = parties.get(player);
                if (party == null) { Msg.send(player, "<red>먼저 <white>/party create</white> 로 파티를 만드세요."); return; }
                if (!party.leader().equals(player.getUniqueId())) { Msg.send(player, "<red>파티장만 초대할 수 있습니다."); return; }
                if (args.length < 2) { Msg.send(player, "<red>사용법: /party invite <플레이어>"); return; }
                if (party.size() >= parties.maxSize()) { Msg.send(player, "<red>파티가 가득 찼습니다."); return; }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) { Msg.send(player, "<red>접속 중인 플레이어가 아닙니다."); return; }
                if (parties.get(target) != null) { Msg.send(player, "<red>그 플레이어는 이미 파티에 속해 있습니다."); return; }
                parties.invite(party, target);
                Msg.send(player, "<green><name>님을 초대했습니다.", Msg.p("name", target.getName()));
                Msg.send(target, "<yellow><party>에서 초대했습니다. <click:run_command:'/party accept'><green><u>[수락]</u></green></click> <gray>(/party accept)",
                        Msg.p("party", party.name()));
            }
            case "accept" -> {
                if (parties.get(player) != null) { Msg.send(player, "<red>이미 파티에 속해 있습니다."); return; }
                Party party = parties.accept(player);
                if (party == null) { Msg.send(player, "<red>받은 초대가 없거나 파티가 가득 찼습니다."); return; }
                for (Player p : party.onlineMembers()) {
                    Msg.send(p, "<green><name>님이 <party>에 합류했습니다. (<n>/<max>)",
                            Msg.p("name", player.getName()), Msg.p("party", party.name()),
                            Msg.p("n", "" + party.size()), Msg.p("max", "" + parties.maxSize()));
                }
            }
            case "leave" -> {
                Party party = parties.get(player);
                if (party == null) { Msg.send(player, "<red>속한 파티가 없습니다."); return; }
                parties.leave(player);
                Msg.send(player, "<yellow>파티를 떠났습니다.");
                for (Player p : party.onlineMembers()) {
                    Msg.send(p, "<yellow><name>님이 파티를 떠났습니다.", Msg.p("name", player.getName()));
                }
            }
            case "list" -> {
                if (parties.parties().isEmpty()) { Msg.send(player, "<gray>파티가 없습니다."); return; }
                for (Party party : parties.parties()) {
                    StringBuilder names = new StringBuilder();
                    for (UUID id : party.members()) {
                        if (!names.isEmpty()) names.append(", ");
                        if (party.isDummy(id)) {
                            names.append(party.dummyName(id)).append("(더미)");
                            continue;
                        }
                        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
                        names.append(op.getName()).append(op.isOnline() ? "" : "(오프라인)");
                    }
                    Msg.send(player, "<gold><party></gold> <gray>(<n>/<max>)</gray> <white><names>",
                            Msg.p("party", party.name()), Msg.p("n", "" + party.size()),
                            Msg.p("max", "" + parties.maxSize()), Msg.p("names", names.toString()));
                }
            }
            default -> Msg.send(player, "<yellow>/party create · invite <이름> · accept · leave · list");
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase();
            return SUBS.stream().filter(s -> s.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("invite")) {
            String prefix = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(prefix)).toList();
        }
        return List.of();
    }
}
