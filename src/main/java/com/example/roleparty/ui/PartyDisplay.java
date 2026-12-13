package com.example.roleparty.ui;

import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.GameState;
import com.example.roleparty.game.PlayerStart;
import com.example.roleparty.game.Role;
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
import java.util.function.Consumer;

/**
 * 파티원 알아보기
 *  - 이름표·탭 목록: 파티 색 + [A] 표식 + 게임 중 역할 (역할은 show-roles-to-all 설정에 따라 모두/같은 파티원에게)
 *  - 오른쪽 사이드바: 내 파티원 목록 (대기실: 접속 상태 / 게임 중: 역할·체력·위치)
 *
 * 파티마다 전용 스코어보드를 만들고, 파티원 한 명당 팀 하나를 모든 스코어보드에 맞춰 둔다 (팀 접미사 = 역할).
 * 파티가 없는 사람은 공용(neutral) 스코어보드를 본다. 스코어보드는 플러그인 메모리에만 있고 저장되지 않는다.
 */
public final class PartyDisplay {

    private static final String TEAM_PREFIX = "rp_";
    private static final String SIDEBAR = "rp_side";
    private static final int MAX_LINES = 15;

    private final Plugin plugin;
    private final PartyManager parties;
    private final GameManager game;
    private final PlayerStart playerStart;

    private final Scoreboard neutral;
    private final Map<Integer, Scoreboard> boards = new HashMap<>();
    /** 마지막으로 보낸 탭 목록 이름 (MiniMessage) */
    private final Map<UUID, String> listNameState = new HashMap<>();
    private BukkitTask task;

    public PartyDisplay(Plugin plugin, PartyManager parties, GameManager game, PlayerStart playerStart) {
        this.plugin = plugin;
        this.parties = parties;
        this.game = game;
        this.playerStart = playerStart;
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

        // 파티원 한 명당 팀 하나 (이름표 뒤에 그 사람의 역할을 붙이기 위해)
        Map<String, Member> wanted = wantedTeams(list);
        for (Party viewer : list) syncTeams(boards.get(viewer.id()), viewer, wanted);
        syncTeams(neutral, null, wanted);

        for (Party party : list) updateSidebar(party, boards.get(party.id()));

        for (Player p : Bukkit.getOnlinePlayers()) {
            Party party = parties.get(p);
            Scoreboard target = party == null ? neutral : boards.get(party.id());
            if (p.getScoreboard() != target) p.setScoreboard(target);
            updateListName(p, party);
        }
        listNameState.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    /** 탭 목록 이름: [A] 이름 + (게임 중, 모두에게 보이게 설정했으면) 역할. 바뀔 때만 전송 */
    private void updateListName(Player p, Party party) {
        String mini = null;
        if (party != null) {
            String roles = game.rolesVisible(party, null) ? roleSuffix(party, p.getUniqueId()) : "";
            mini = party.tagMini() + " " + party.paint(Msg.escape(p.getName())) + roles;
        }
        String key = mini == null ? "" : mini;
        if (key.equals(listNameState.put(p.getUniqueId(), key))) return;
        p.playerListName(mini == null ? null : Msg.mm(mini));
    }

    /** 게임 중이면 " [파괴]" 같은 역할 표시, 아니면 빈 문자열 */
    private String roleSuffix(Party party, UUID member) {
        if (!game.isRunning() || game.isEliminated(party) || Bukkit.getPlayer(member) == null) return "";
        Set<Role> roles = game.rolesOf(party, member);
        return " <dark_gray>[</dark_gray>" + Msg.roles(roles) + "<dark_gray>]</dark_gray>";
    }

    // ------------------------------------------------------------------ 이름표 (팀)

    /** 팀 하나 = 파티원 한 명 */
    private record Member(Party party, UUID id, String name) {}

    private static Map<String, Member> wantedTeams(List<Party> list) {
        Map<String, Member> wanted = new HashMap<>();
        for (Party party : list) {
            List<UUID> members = party.members();
            for (int i = 0; i < members.size(); i++) {
                UUID id = members.get(i);
                if (party.isDummy(id)) continue;
                String playerName = Bukkit.getOfflinePlayer(id).getName();
                if (playerName != null) wanted.put(TEAM_PREFIX + party.id() + "_" + i, new Member(party, id, playerName));
            }
        }
        return wanted;
    }

    /** @param viewer 이 스코어보드를 보는 파티 (파티 없는 사람용이면 null) */
    private void syncTeams(Scoreboard board, Party viewer, Map<String, Member> wanted) {
        for (Team team : new ArrayList<>(board.getTeams())) {
            if (team.getName().startsWith(TEAM_PREFIX) && !wanted.containsKey(team.getName())) team.unregister();
        }
        for (Map.Entry<String, Member> e : wanted.entrySet()) {
            Member m = e.getValue();
            Team team = board.getTeam(e.getKey());
            if (team == null) {
                // 팀 이름에 파티 id 가 들어 있어 색·표식은 바뀌지 않으므로 만들 때 한 번만
                team = board.registerNewTeam(e.getKey());
                team.setCanSeeFriendlyInvisibles(true);
                team.setAllowFriendlyFire(false);
                team.color(m.party().color());
                team.prefix(Msg.mm(m.party().tagMini() + " "));
            }
            String suffix = game.rolesVisible(m.party(), viewer) ? roleSuffix(m.party(), m.id()) : "";
            setIfChanged(team.suffix(), Msg.mm(suffix), team::suffix);
            syncEntries(team, Set.of(m.name()));
        }
    }

    /** 같은 값이면 다시 보내지 않음 (매번 보내면 패킷이 계속 나감) */
    private static void setIfChanged(Component current, Component next, Consumer<Component> setter) {
        if (!next.equals(current)) setter.accept(next);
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
            if (game.isEliminated(party)) {
                lines.add(Msg.mm("<red>탈락 - 파티원이 모두 나갔음"));
            } else if (state == GameState.RUNNING) {
                lines.add(Msg.mm("<gray>교대까지 <white><t>", Msg.p("t", Msg.time(game.secondsUntilRotate()))));
            } else {
                lines.add(Msg.mm("<gold>게임 종료 - 곧 대기실로"));
            }
            lines.add(Component.empty());
        } else {
            lines.add(Msg.mm("<gray>파티원 <white><n>/<max>", Msg.p("n", party.size()), Msg.p("max", parties.maxSize())));
            if (playerStart.enabled() && state == GameState.LOBBY) {
                lines.add(Msg.mm(playerStart.isReady(party) ? "<green>✔ 준비 완료" : "<yellow>준비 전 <gray>· 파티장 /party ready"));
                lines.add(Msg.mm(playerStart.status()));
            }
        }

        boolean showRoles = state == GameState.RUNNING && !game.isEliminated(party);
        for (UUID id : party.members()) lines.add(memberLine(party, id, inGame, showRoles));

        lines.add(Component.empty());
        lines.add(Msg.mm("<gray>/party <dark_gray>파티 메뉴 · <gray>/party roles <dark_gray>역할"));
        lines.add(Msg.mm("<gray>/pc <white>메시지</white> <dark_gray>파티 채팅"));
        return lines;
    }

    private Component memberLine(Party party, UUID id, boolean inGame, boolean showRoles) {
        String leader = id.equals(party.leader()) ? " <gold>★</gold>" : "";

        if (party.isDummy(id)) {
            String roles = showRoles ? Msg.roles(game.rolesOf(party, id)) + " " : "";
            return Msg.mm(roles + "<gray>○ <name> <dark_gray>(더미)", Msg.p("name", party.dummyName(id)));
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(id);
        var name = Msg.p("name", op.getName() != null ? op.getName() : "?");
        Player p = op.getPlayer();
        if (p == null) {
            // 접속이 끊긴 파티원: 역할은 남은 파티원에게 넘어가 있음
            return Msg.mm("<dark_gray>● <name> (" + (inGame ? "접속 끊김" : "오프라인") + ")" + leader, name);
        }
        if (!inGame) return Msg.mm("<green>● </green><white><name></white>" + leader, name);

        String roles = showRoles ? Msg.roles(game.rolesOf(party, id)) + " " : "";
        String where = p.getWorld().getEnvironment() == World.Environment.NETHER ? " <dark_red>[네더]" : "";
        if (p.isDead()) return Msg.mm(roles + "<white><name></white> <dark_gray>사망" + where, name);

        int hp = (int) Math.ceil(p.getHealth());
        String hpColor = hp <= 6 ? "red" : hp <= 12 ? "yellow" : "green";
        return Msg.mm(roles + "<white><name></white> <" + hpColor + ">❤<hp></" + hpColor + ">" + where, name, Msg.p("hp", hp));
    }
}
