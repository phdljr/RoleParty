package com.example.roleparty.game;

import com.example.roleparty.config.Settings;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 관리자 없이 플레이어가 게임 시작 (player-start.enabled).
 * 파티장이 '준비'를 누르고, 파티가 최소 개수 이상이면서 모든 파티가 준비되면 자동으로 시작한다.
 * 파티원이 들어오거나 나가면 그 파티의 준비는 풀린다.
 */
public final class PlayerStart {

    private final Settings settings;
    private final PartyManager parties;
    private final GameManager game;
    /** 준비 상태가 바뀐 뒤 호출 (열린 메뉴 갱신 등) */
    private final Runnable onChange;

    public PlayerStart(Settings settings, PartyManager parties, GameManager game, Runnable onChange) {
        this.settings = settings;
        this.parties = parties;
        this.game = game;
        this.onChange = onChange;
    }

    public boolean enabled() {
        return settings.playerStartEnabled();
    }

    public boolean isReady(Party party) {
        return game.readyCheck().isReady(party.id(), party.members());
    }

    public long readyCount() {
        return parties.parties().stream().filter(this::isReady).count();
    }

    /** 사이드바·메뉴용 한 줄 요약 (MiniMessage) */
    public String status() {
        int total = parties.parties().size();
        int min = settings.playerStartMinParties();
        String base = "<gray>준비 <white>" + readyCount() + "/" + total + "</white> 파티";
        return total < min ? base + " <dark_gray>(" + min + "파티 이상 필요)" : base;
    }

    /** 파티장의 준비/준비 해제 */
    public void toggle(Player player) {
        if (!enabled()) {
            Msg.send(player, "<red>지금은 관리자만 게임을 시작할 수 있습니다.");
            return;
        }
        if (game.state() != GameState.LOBBY) {
            Msg.send(player, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        Party party = parties.get(player);
        if (party == null) {
            Msg.send(player, "<red>먼저 파티를 만드세요.");
            return;
        }
        if (!party.leader().equals(player.getUniqueId())) {
            Msg.send(player, "<red>준비는 파티장만 할 수 있습니다.");
            return;
        }
        if (!isReady(party)) {
            String problem = game.startProblem(party);
            if (problem != null) {
                Msg.send(player, "<red>" + problem);
                return;
            }
        }

        boolean now = game.readyCheck().toggle(party.id(), party.members());
        Msg.broadcast(party.tagMini() + " " + party.paint("<party>") + (now ? " <green>준비 완료!" : " <yellow>준비 해제")
                        + " <gray>(<status>)",
                Msg.p("party", party.name()), Msg.pm("status", status()));
        for (Player p : party.onlineMembers()) {
            p.playSound(p.getLocation(), now ? Sound.BLOCK_NOTE_BLOCK_PLING : Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 1.2f);
        }
        onChange.run();
        check();
    }

    /**
     * 모든 파티가 준비됐으면 시작. 준비를 누를 때와 파티 구성이 바뀔 때(준비 안 한 파티가 해산하는 경우 등) 호출.
     */
    public void check() {
        if (!enabled() || game.state() != GameState.LOBBY) return;
        List<Party> list = parties.parties();
        game.readyCheck().retain(list.stream().map(Party::id).collect(Collectors.toSet()));
        if (list.isEmpty() || list.size() < settings.playerStartMinParties()) return;
        for (Party party : list) {
            if (!isReady(party) || game.startProblem(party) != null) return;
        }
        Msg.broadcast("<green><bold>모든 파티가 준비되었습니다!</bold> 게임을 시작합니다.");
        game.start(Bukkit.getConsoleSender(), null);
    }
}
