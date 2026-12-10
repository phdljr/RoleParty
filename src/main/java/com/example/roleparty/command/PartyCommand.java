package com.example.roleparty.command;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.GameState;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** /party create | invite <플레이어> | accept | leave | list */
public final class PartyCommand extends SubcommandCommand {

    private final PartyManager parties;
    private final GameManager game;

    public PartyCommand(PartyManager parties, GameManager game) {
        super("party");
        this.parties = parties;
        this.game = game;

        playerSub("create", "", this::create);
        playerSub("invite", "<플레이어>", this::invite,
                args -> args.length == 1
                        ? startingWith(args[0], Bukkit.getOnlinePlayers().stream().map(Player::getName))
                        : List.of());
        playerSub("accept", "", this::accept);
        playerSub("leave", "", this::leave);
        sub("list", "", (sender, args) -> list(sender));
    }

    /** 파티 구성 변경은 대기 중에만 */
    private boolean inLobby(Player player) {
        if (game.state() == GameState.LOBBY) return true;
        Msg.send(player, "<red>게임 중에는 파티를 바꿀 수 없습니다.");
        return false;
    }

    private void create(Player player, String[] args) {
        if (!inLobby(player)) return;
        if (parties.get(player) != null) {
            Msg.send(player, "<red>이미 파티에 속해 있습니다. <white>/party leave</white> 후 다시 시도하세요.");
            return;
        }
        Party party = parties.create(player);
        Msg.send(player, "<green><party>를 만들었습니다. <white>/party invite <이름></white> 으로 초대하세요.",
                Msg.p("party", party.name()));
    }

    private void invite(Player player, String[] args) {
        if (!inLobby(player)) return;
        Party party = parties.get(player);
        if (party == null) { Msg.send(player, "<red>먼저 <white>/party create</white> 로 파티를 만드세요."); return; }
        if (!party.leader().equals(player.getUniqueId())) { Msg.send(player, "<red>파티장만 초대할 수 있습니다."); return; }
        if (args.length < 1) { Msg.send(player, "<red>사용법: /party invite <플레이어>"); return; }
        if (party.size() >= parties.maxSize()) { Msg.send(player, "<red>파티가 가득 찼습니다."); return; }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) { Msg.send(player, "<red>접속 중인 플레이어가 아닙니다."); return; }
        if (parties.get(target) != null) { Msg.send(player, "<red>그 플레이어는 이미 파티에 속해 있습니다."); return; }

        parties.invite(party, target);
        Msg.send(player, "<green><name>님을 초대했습니다.", Msg.p("name", target.getName()));
        Msg.send(target, "<yellow><party>에서 초대했습니다. <click:run_command:'/party accept'><green><u>[수락]</u></green></click> <gray>(/party accept)",
                Msg.p("party", party.name()));
    }

    private void accept(Player player, String[] args) {
        if (!inLobby(player)) return;
        if (parties.get(player) != null) { Msg.send(player, "<red>이미 파티에 속해 있습니다."); return; }
        Party party = parties.accept(player);
        if (party == null) { Msg.send(player, "<red>받은 초대가 없거나 파티가 가득 찼습니다."); return; }
        for (Player p : party.onlineMembers()) {
            Msg.send(p, "<green><name>님이 <party>에 합류했습니다. (<n>/<max>)",
                    Msg.p("name", player.getName()), Msg.p("party", party.name()),
                    Msg.p("n", party.size()), Msg.p("max", parties.maxSize()));
        }
    }

    private void leave(Player player, String[] args) {
        if (!inLobby(player)) return;
        Party party = parties.get(player);
        if (party == null) { Msg.send(player, "<red>속한 파티가 없습니다."); return; }
        parties.leave(player);
        Msg.send(player, "<yellow>파티를 떠났습니다.");
        for (Player p : party.onlineMembers()) {
            Msg.send(p, "<yellow><name>님이 파티를 떠났습니다.", Msg.p("name", player.getName()));
        }
    }

    private void list(org.bukkit.command.CommandSender sender) {
        if (parties.parties().isEmpty()) { Msg.send(sender, "<gray>파티가 없습니다."); return; }
        for (Party party : parties.parties()) {
            String names = party.members().stream().map(id -> memberName(party, id)).collect(Collectors.joining(", "));
            Msg.send(sender, party.tagMini() + " " + party.paint("<party>") + " <gray>(<n>/<max>)</gray> <white><names>",
                    Msg.p("party", party.name()), Msg.p("n", party.size()),
                    Msg.p("max", parties.maxSize()), Msg.p("names", names));
        }
    }

    private static String memberName(Party party, UUID id) {
        if (party.isDummy(id)) return party.dummyName(id) + "(더미)";
        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
        return op.getName() + (op.isOnline() ? "" : "(오프라인)");
    }
}
