package com.example.roleparty.party;

import com.example.roleparty.util.Msg;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * 파티 조작 (명령어와 GUI 공용). 조건 검사와 결과 메시지를 한 곳에서 처리한다.
 * 파티 구성 변경은 대기 중(editable)일 때만 가능.
 */
public final class PartyService {

    private final PartyManager parties;
    private final BooleanSupplier editable;
    /** 파티 구성이 바뀐 뒤 호출 (열린 메뉴 갱신 등) */
    private final Runnable onChange;

    public PartyService(PartyManager parties, BooleanSupplier editable, Runnable onChange) {
        this.parties = parties;
        this.editable = editable;
        this.onChange = onChange;
    }

    public PartyManager parties() { return parties; }

    public boolean canEdit() { return editable.getAsBoolean(); }

    // ------------------------------------------------------------------ 조작

    public boolean create(Player player) {
        if (!checkEditable(player)) return false;
        if (parties.get(player) != null) {
            Msg.send(player, "<red>이미 파티에 속해 있습니다. 먼저 파티를 나가세요.");
            return false;
        }
        Party party = parties.create(player);
        Msg.send(player, "<green><party>를 만들었습니다. <white>/party</white> 메뉴나 <white>/party invite</white> 로 초대하세요.",
                Msg.p("party", party.name()));
        return changed();
    }

    public boolean invite(Player leader, Player target) {
        Party party = leaderParty(leader);
        if (party == null) return false;
        if (target == null) { Msg.send(leader, "<red>접속 중인 플레이어가 아닙니다."); return false; }
        if (target.equals(leader)) { Msg.send(leader, "<red>자기 자신은 초대할 수 없습니다."); return false; }
        if (party.size() >= parties.maxSize()) { Msg.send(leader, "<red>파티가 가득 찼습니다."); return false; }
        if (parties.get(target) != null) { Msg.send(leader, "<red>그 플레이어는 이미 파티에 속해 있습니다."); return false; }

        parties.invite(party, target);
        Msg.send(leader, "<green><name>님을 초대했습니다.", Msg.p("name", target.getName()));
        Msg.send(target, "<yellow><party>에서 초대했습니다. <click:run_command:'/party accept'><green><u>[수락]</u></green></click> "
                + "<gray>(/party accept 또는 /party 메뉴)", Msg.p("party", party.name()));
        return changed();
    }

    public boolean accept(Player player) {
        if (!checkEditable(player)) return false;
        if (parties.get(player) != null) { Msg.send(player, "<red>이미 파티에 속해 있습니다."); return false; }
        Party party = parties.accept(player);
        if (party == null) { Msg.send(player, "<red>받은 초대가 없거나 파티가 가득 찼습니다."); return false; }
        broadcast(party, "<green><name>님이 <party>에 합류했습니다. (<n>/<max>)",
                Msg.p("name", player.getName()), Msg.p("party", party.name()),
                Msg.p("n", party.size()), Msg.p("max", parties.maxSize()));
        return changed();
    }

    public boolean leave(Player player) {
        if (!checkEditable(player)) return false;
        Party party = parties.get(player);
        if (party == null) { Msg.send(player, "<red>속한 파티가 없습니다."); return false; }
        parties.leave(player);
        Msg.send(player, "<yellow>파티를 떠났습니다.");
        broadcast(party, "<yellow><name>님이 파티를 떠났습니다.", Msg.p("name", player.getName()));
        return changed();
    }

    public boolean kick(Player leader, UUID target) {
        Party party = leaderParty(leader);
        if (party == null) return false;
        if (target.equals(leader.getUniqueId())) { Msg.send(leader, "<red>자기 자신은 강퇴할 수 없습니다. 파티 나가기를 쓰세요."); return false; }
        if (!party.isMember(target)) { Msg.send(leader, "<red>우리 파티원이 아닙니다."); return false; }

        String name = memberName(party, target);
        parties.kick(party, target);
        broadcast(party, "<yellow><name>님이 파티에서 강퇴되었습니다.", Msg.p("name", name));
        Player kicked = Bukkit.getPlayer(target);
        if (kicked != null) Msg.send(kicked, "<red><party>에서 강퇴되었습니다.", Msg.p("party", party.name()));
        return changed();
    }

    public boolean transferLeader(Player leader, UUID target) {
        Party party = leaderParty(leader);
        if (party == null) return false;
        if (party.isDummy(target)) { Msg.send(leader, "<red>더미에게는 파티장을 넘길 수 없습니다."); return false; }
        if (!parties.transferLeader(party, target)) { Msg.send(leader, "<red>우리 파티원에게만 넘길 수 있습니다."); return false; }
        broadcast(party, "<gold><name>님이 새 파티장이 되었습니다.", Msg.p("name", memberName(party, target)));
        return changed();
    }

    /** 대기 중에 파티장이 나가면 접속 중인 다른 파티원에게 파티장을 넘긴다 */
    public void handleQuit(Player player) {
        if (!canEdit()) return;
        Party party = parties.get(player);
        if (party == null || !party.leader().equals(player.getUniqueId())) return;
        party.members().stream()
                .filter(id -> !id.equals(player.getUniqueId()) && !party.isDummy(id) && Bukkit.getPlayer(id) != null)
                .findFirst()
                .filter(next -> parties.transferLeader(party, next))
                .ifPresent(next -> {
                    for (Player p : party.onlineMembers()) {
                        if (!p.equals(player)) {
                            Msg.send(p, "<gold>파티장 <old>님이 나가서 <name>님이 새 파티장이 되었습니다.",
                                    Msg.p("old", player.getName()), Msg.p("name", memberName(party, next)));
                        }
                    }
                });
    }

    /** 열린 메뉴 등 다시 그리기 */
    public void refresh() {
        onChange.run();
    }

    // ------------------------------------------------------------------ 조회

    /** 표시용 파티원 이름 (더미·오프라인 표시 없이) */
    public static String memberName(Party party, UUID id) {
        if (party.isDummy(id)) return party.dummyName(id);
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name != null ? name : "?";
    }

    /** 목록용 이름: 더미·오프라인 표시 포함 */
    public static String memberLabel(Party party, UUID id) {
        if (party.isDummy(id)) return party.dummyName(id) + "(더미)";
        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
        return memberName(party, id) + (op.isOnline() ? "" : "(오프라인)");
    }

    // ------------------------------------------------------------------ 내부

    private boolean checkEditable(Player player) {
        if (canEdit()) return true;
        Msg.send(player, "<red>게임 중에는 파티를 바꿀 수 없습니다.");
        return false;
    }

    /** 파티장만 할 수 있는 조작: 조건을 만족하면 파티, 아니면 null (메시지 전송) */
    private Party leaderParty(Player player) {
        if (!checkEditable(player)) return null;
        Party party = parties.get(player);
        if (party == null) { Msg.send(player, "<red>먼저 파티를 만드세요."); return null; }
        if (!party.leader().equals(player.getUniqueId())) { Msg.send(player, "<red>파티장만 할 수 있습니다."); return null; }
        return party;
    }

    private static void broadcast(Party party, String text, TagResolver... resolvers) {
        for (Player p : party.onlineMembers()) Msg.send(p, text, resolvers);
    }

    private boolean changed() {
        onChange.run();
        return true;
    }
}
