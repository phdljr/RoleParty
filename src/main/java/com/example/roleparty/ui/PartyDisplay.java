package com.example.roleparty.ui;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.GameState;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 파티원 알아보기
 *  - 이름표·탭 목록: 파티 색 + [A] 표식 (모든 사람에게 보임)
 *  - 오른쪽 사이드바: 내 파티원 목록 (대기실: 접속 상태 / 게임 중: 역할·체력·위치)
 *
 * 파티마다 전용 스코어보드를 만들고, 모든 스코어보드에 모든 파티의 팀을 똑같이 맞춰 둔다.
 * 파티가 없는 사람은 공용(neutral) 스코어보드를 본다. 스코어보드는 플러그인 메모리에만 있고 저장되지 않는다.
 */
public final class PartyDisplay {

    private static final String TEAM_PREFIX = "rp_";
    private static final String SIDEBAR = "rp_side";
    private static final int MAX_LINES = 15;
    /** 탭 목록 이름 상태: 파티 없음 */
    private static final int NO_PARTY = 0;

    private final Plugin plugin;
    private final PartyManager parties;
    private final GameManager game;

    private final Scoreboard neutral;
    private final Map<Integer, Scoreboard> boards = new HashMap<>();
    /** 마지막으로 보낸 탭 목록 이름 (플레이어 → 파티 id) */
    private final Map<UUID, Integer> listNameState = new HashMap<>();
    private BukkitTask task;

    public PartyDisplay(Plugin plugin, PartyManager parties, GameManager game) {
        this.plugin = plugin;
        this.parties = parties;
        this.game = game;
        this.neutral = Bukkit.getScoreboardManager().getNewScoreboard();
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::update, 10L, 10L);
    }

    /** 플러그인 종료 시: 모두 기본 스코어보드·이름으로 되돌림 */
    public void stop() {
        if (task != null) task.cancel();
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setScoreboard(main);
            p.playerListName(null);
        }
        boards.clear();
        listNameState.clear();
    }

    /** 0.5초마다 호출: 팀/사이드바/탭 이름을 현재 파티 상태에 맞춘다 */
    private void update() {
        List<Party> list = parties.parties();
        Set<Integer> alive = new HashSet<>();
        for (Party party : list) {
            alive.add(party.id());
            boards.computeIfAbsent(party.id(), id -> Bukkit.getScoreboardManager().getNewScoreboard());
        }
        boards.keySet().removeIf(id -> !alive.contains(id));

        List<Scoreboard> all = new ArrayList<>(boards.values());
        all.add(neutral);
        for (Scoreboard board : all) syncTeams(board, list, alive);

        for (Party party : list) updateSidebar(party, boards.get(party.id()));

        for (Player p : Bukkit.getOnlinePlayers()) {
            Party party = parties.get(p);
            Scoreboard target = party == null ? neutral : boards.get(party.id());
            if (p.getScoreboard() != target) p.setScoreboard(target);
            updateListName(p, party);
        }
        listNameState.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    /** 탭 목록 이름: 바뀔 때만 전송 */
    private void updateListName(Player p, Party party) {
        int key = party == null ? NO_PARTY : party.id();
        Integer last = listNameState.put(p.getUniqueId(), key);
        if (last != null && last == key) return;
        p.playerListName(party == null ? null
                : Msg.mm(party.tagMini() + " " + party.paint("<name>"), Msg.p("name", p.getName())));
    }

    // ------------------------------------------------------------------ 이름표 색 (팀)

    private void syncTeams(Scoreboard board, List<Party> list, Set<Integer> alive) {
        for (Team team : new ArrayList<>(board.getTeams())) {
            if (team.getName().startsWith(TEAM_PREFIX) && !alive.contains(teamPartyId(team))) team.unregister();
        }
        for (Party party : list) {
            String name = TEAM_PREFIX + party.id();
            Team team = board.getTeam(name);
            if (team == null) {
                team = board.registerNewTeam(name);
                team.setCanSeeFriendlyInvisibles(true);
                team.setAllowFriendlyFire(false);
            }
            team.color(party.color());
            team.prefix(Msg.mm(party.tagMini() + " "));
            syncEntries(team, realMemberNames(party));
        }
    }

    /** 팀 이름에서 파티 id, 형식이 다르면 -1 */
    private static int teamPartyId(Team team) {
        try {
            return Integer.parseInt(team.getName().substring(TEAM_PREFIX.length()));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static Set<String> realMemberNames(Party party) {
        Set<String> names = new HashSet<>();
        for (UUID id : party.members()) {
            if (party.isDummy(id)) continue;
            String playerName = Bukkit.getOfflinePlayer(id).getName();
            if (playerName != null) names.add(playerName);
        }
        return names;
    }

    private static void syncEntries(Team team, Set<String> wanted) {
        for (String entry : new HashSet<>(team.getEntries())) {
            if (!wanted.contains(entry)) team.removeEntry(entry);
        }
        for (String entry : wanted) {
            if (!team.hasEntry(entry)) team.addEntry(entry);
        }
    }

    // ------------------------------------------------------------------ 사이드바

    private void updateSidebar(Party party, Scoreboard board) {
        Component title = Msg.mm("<bold>" + party.tagMini() + " " + party.paint("<party>"), Msg.p("party", party.name()));
        Objective obj = board.getObjective(SIDEBAR);
        if (obj == null) {
            obj = board.registerNewObjective(SIDEBAR, Criteria.DUMMY, title);
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            obj.numberFormat(NumberFormat.blank());
        }
        obj.displayName(title);

        List<Component> lines = buildLines(party);
        int count = Math.min(lines.size(), MAX_LINES);
        for (int i = 0; i < count; i++) {
            var score = obj.getScore(entry(i));
            score.setScore(count - i);
            score.customName(lines.get(i));
        }
        for (int i = count; i < MAX_LINES; i++) board.resetScores(entry(i));
    }

    /** 플레이어 이름과 겹치지 않는 줄 이름 ('#' 은 이름에 쓸 수 없음) */
    private static String entry(int i) {
        return "#rp" + i;
    }

    private List<Component> buildLines(Party party) {
        List<Component> lines = new ArrayList<>();
        GameState state = game.state();
        boolean inGame = state.inProgress();

        if (inGame && game.goal() != null) {
            lines.add(Msg.mm("<yellow>목표 <white><goal>", Msg.p("goal", game.goal().displayName())));
            lines.add(state == GameState.RUNNING
                    ? Msg.mm("<gray>교대까지 <white><t>", Msg.p("t", Msg.time(game.secondsUntilRotate())))
                    : Msg.mm("<gold>게임 종료 - 곧 대기실로"));
            lines.add(Component.empty());
        } else {
            lines.add(Msg.mm("<gray>파티원 <white><n>/<max>", Msg.p("n", party.size()), Msg.p("max", parties.maxSize())));
        }

        for (UUID id : party.members()) lines.add(memberLine(party, id, inGame));

        lines.add(Component.empty());
        lines.add(Msg.mm("<gray>/pc <white>메시지</white> <dark_gray>파티 채팅"));
        lines.add(Msg.mm("<gray>/pc <dark_gray>채팅 모드 전환"));
        return lines;
    }

    private Component memberLine(Party party, UUID id, boolean inGame) {
        String roles = inGame ? Msg.roles(game.rolesOf(party, id)) + " " : "";
        String leader = id.equals(party.leader()) ? " <gold>★</gold>" : "";

        if (party.isDummy(id)) {
            return Msg.mm(roles + "<gray>○ <name> <dark_gray>(더미)", Msg.p("name", party.dummyName(id)));
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
        var name = Msg.p("name", op.getName() != null ? op.getName() : "?");
        Player p = op.getPlayer();
        if (p == null) return Msg.mm(roles + "<dark_gray>● <name> (오프라인)" + leader, name);
        if (!inGame) return Msg.mm("<green>● </green><white><name></white>" + leader, name);

        String where = p.getWorld().getEnvironment() == World.Environment.NETHER ? " <dark_red>[네더]" : "";
        if (p.isDead()) return Msg.mm(roles + "<white><name></white> <dark_gray>사망" + where, name);

        int hp = (int) Math.ceil(p.getHealth());
        String hpColor = hp <= 6 ? "red" : hp <= 12 ? "yellow" : "green";
        return Msg.mm(roles + "<white><name></white> <" + hpColor + ">❤<hp></" + hpColor + ">" + where, name, Msg.p("hp", hp));
    }
}
