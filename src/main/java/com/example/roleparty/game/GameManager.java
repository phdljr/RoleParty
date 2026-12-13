package com.example.roleparty.game;

import com.example.roleparty.config.Settings;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.party.PartyService;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.PlayerStates;
import com.example.roleparty.world.GameWorlds;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 게임 진행 상태 머신
 * LOBBY → (start) → COUNTDOWN: 야생 월드 생성 + 카운트다운 → RUNNING: 역할 교대·목표 체크·접속 확인
 *       → (win) → ENDING: 축하 후 → LOBBY: 대기실 귀환 + 월드 삭제
 *
 * 접속 끊김 처리
 *  - 나간 파티원의 역할은 접속 중인 파티원에게 다시 나눠 준다 (돌아오면 다시 원래대로)
 *  - 다시 들어오면 게임 월드(파티 시작 지점)로 복귀. 이번 게임에 처음 들어오는 사람은 초기화 후 합류
 *  - 파티원 전원이 일정 시간 넘게 없으면 그 파티는 탈락. 다른 파티가 모두 탈락하면 남은 파티가 우승
 */
public final class GameManager {

    private final Plugin plugin;
    private final Settings settings;
    private final PartyManager parties;
    private final GameWorlds worlds;
    private final LobbyService lobby;
    private final PenaltyService penalties;
    private final GoalPool goals;
    private final Attendance attendance = new Attendance();
    private final ReadyCheck ready = new ReadyCheck();
    private final RoleBossBars bars = new RoleBossBars();

    private GameState state = GameState.LOBBY;
    private Goal goal;
    private int rotation;
    private int secondsUntilRotate;
    private int elapsedSeconds;
    private BukkitTask task;

    public GameManager(Plugin plugin, Settings settings, PartyManager parties, GameWorlds worlds, LobbyService lobby) {
        this.plugin = plugin;
        this.settings = settings;
        this.parties = parties;
        this.worlds = worlds;
        this.lobby = lobby;
        this.penalties = new PenaltyService(settings);
        this.goals = new GoalPool(settings::disabledGoalNames, settings::saveDisabledGoals);
    }

    // ------------------------------------------------------------------ 조회

    public GameState state() { return state; }
    public Goal goal() { return goal; }
    public boolean isRunning() { return state == GameState.RUNNING; }
    public int rotation() { return rotation; }
    public int secondsUntilRotate() { return secondsUntilRotate; }
    public int elapsedSeconds() { return elapsedSeconds; }
    public GameWorlds worlds() { return worlds; }
    public LobbyService lobby() { return lobby; }
    /** 파티별 준비 상태 (게임을 시작하면 모두 해제) */
    public ReadyCheck readyCheck() { return ready; }
    /** 무작위 후보 목표 관리 */
    public GoalPool goals() { return goals; }

    /** 이번 게임에서 탈락한 파티인지 */
    public boolean isEliminated(Party party) {
        return state.inProgress() && attendance.isEliminated(party.id());
    }

    /** 파티원 전원이 접속하지 않은 시간(초) */
    public int absentSeconds(Party party) {
        return attendance.absentSeconds(party.id());
    }

    /** 진행 중(RUNNING/ENDING)인 게임에 참여 중인(탈락하지 않은) 파티원인지 */
    public boolean isPlaying(Player player) {
        if (!state.inProgress()) return false;
        Party party = parties.get(player);
        return party != null && !attendance.isEliminated(party.id());
    }

    /** 게임 중인 파티원이면 현재 역할, 아니면 null (= 제한 없음) */
    public Set<Role> rolesOf(Player player) {
        if (!isRunning() || !isPlaying(player)) return null;
        return rolesOf(parties.get(player), player.getUniqueId());
    }

    /** 파티원의 현재 역할 (접속이 끊긴 파티원은 빼고 나눈 결과, 더미 포함) */
    public Set<Role> rolesOf(Party party, UUID member) {
        return party.rolesOf(member, rotation, activeIn(party), settings.extraMembersMode());
    }

    /** 교대 n번 뒤의 역할 (지금 접속 상태 기준) */
    private Set<Role> rolesAfter(Party party, UUID member, int rotations) {
        return party.rolesOf(member, rotation + rotations, activeIn(party), settings.extraMembersMode());
    }

    /**
     * 역할을 나눠 받을 파티원: 접속 중인 사람과 더미.
     * 재배정이 꺼져 있으면 접속 여부와 관계없이 모두.
     */
    private Predicate<UUID> activeIn(Party party) {
        if (!settings.reassignRolesOnDisconnect()) return id -> true;
        return id -> party.isDummy(id) || Bukkit.getPlayer(id) != null;
    }

    /**
     * 표시용 역할 요약 (MiniMessage), 예: "파괴 Steve, Dan · 설치 Alex · 엔티티 Bob · 지원 Eve".
     * 게임 중이 아니거나 탈락한 파티면 null.
     */
    public String roleSummary(Party party) {
        if (!isRunning() || attendance.isEliminated(party.id())) return null;
        Predicate<UUID> active = activeIn(party);
        RoleAssignment.Mode mode = settings.extraMembersMode();
        StringBuilder sb = new StringBuilder();
        for (Role role : Role.values()) {
            if (!sb.isEmpty()) sb.append(" <dark_gray>·</dark_gray> ");
            sb.append(role.mini()).append(' ').append(names(party, party.holdersOf(role, rotation, active, mode)));
        }
        List<UUID> supporters = party.supporters(rotation, active, mode);
        if (!supporters.isEmpty()) {
            sb.append(" <dark_gray>·</dark_gray> ").append(Msg.SUPPORT).append(' ').append(names(party, supporters));
        }
        return sb.toString();
    }

    private static String names(Party party, List<UUID> ids) {
        if (ids.isEmpty()) return "<gray>없음</gray>";
        return "<white>" + ids.stream().map(id -> Msg.escape(PartyService.memberName(party, id)))
                .collect(Collectors.joining(", ")) + "</white>";
    }

    /** viewer 가 party 의 역할을 볼 수 있는지 (설정에 따라 모두에게 / 같은 파티원에게만) */
    public boolean rolesVisible(Party party, Party viewerParty) {
        return settings.showRolesToAll() || party == viewerParty;
    }

    public void penalize(Player player, Role required) {
        Set<Role> current = rolesOf(player);
        penalties.penalize(player, parties.get(player), required, current == null ? Set.of() : current);
    }

    // ------------------------------------------------------------------ 시작

    public void start(CommandSender sender, Goal forcedGoal) {
        if (state != GameState.LOBBY) {
            Msg.send(sender, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        if (!partiesReady(sender)) return;

        state = GameState.COUNTDOWN;
        ready.clear();
        // 직접 지정한 목표는 꺼져 있어도 허용
        Goal chosen = forcedGoal != null ? forcedGoal : goals.random();

        Msg.broadcast("<yellow>새 야생 월드를 만드는 중입니다... <gray>(잠시 서버가 멈출 수 있습니다)");
        // 메시지가 먼저 전송되도록 다음 틱에 생성
        task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (state != GameState.COUNTDOWN) return;
            if (!worlds.create()) {
                state = GameState.LOBBY;
                Msg.broadcast("<red>야생 월드 생성에 실패했습니다. 서버 로그를 확인하세요.");
                return;
            }
            startCountdown(chosen);
        }, 2L);
    }

    /**
     * 이 파티가 게임을 시작할 수 없는 이유 (MiniMessage, 이름은 이스케이프됨). 시작할 수 있으면 null.
     * 관리자 시작(/game start)과 플레이어 준비(/party ready)가 같은 기준을 쓴다.
     */
    public String startProblem(Party party) {
        String name = Msg.escape(party.name());
        String offline = party.members().stream()
                .filter(id -> !party.isDummy(id) && Bukkit.getPlayer(id) == null)
                .map(id -> Msg.escape(PartyService.memberName(party, id)))
                .collect(Collectors.joining(", "));
        if (!offline.isEmpty()) {
            return name + "의 " + offline + "님이 접속해 있지 않습니다. <gray>(파티장이 /party 메뉴에서 강퇴하거나 접속을 기다리세요)";
        }
        if (settings.requireFullParty() && party.size() < parties.maxSize()) {
            return name + " 인원이 부족합니다 (" + party.size() + "/" + parties.maxSize() + ").";
        }
        return null;
    }

    private boolean partiesReady(CommandSender sender) {
        List<Party> list = parties.parties();
        if (list.isEmpty()) {
            Msg.send(sender, "<red>파티가 없습니다. <white>/party create</white> 로 먼저 파티를 만드세요.");
            return false;
        }
        for (Party party : list) {
            String problem = startProblem(party);
            if (problem != null) {
                Msg.send(sender, "<red>" + problem);
                return false;
            }
        }
        return true;
    }

    private void startCountdown(Goal chosen) {
        int[] count = {settings.countdownSeconds()};
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (count[0] > 0) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    Msg.title(p, "<gold>" + count[0], "<gray>게임 시작까지", Msg.TICK);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
                }
                count[0]--;
            } else {
                cancelTask();
                begin(chosen);
            }
        }, 0L, 20L);
    }

    private void begin(Goal chosen) {
        goal = chosen;
        rotation = 0;
        elapsedSeconds = 0;
        secondsUntilRotate = settings.rotationSeconds();
        penalties.reset();

        World world = worlds.overworld();
        if (settings.setDayOnStart()) {
            world.setTime(1000);
            world.setStorm(false);
            world.setThundering(false);
        }

        List<Party> list = parties.parties();
        attendance.reset(list.size());
        for (int i = 0; i < list.size(); i++) {
            Party party = list.get(i);
            party.setSpawn(worlds.partySpawn(i, list.size(), settings.spawnDistance()));
            // 카운트다운 중에 나간 사람은 다시 들어올 때 합류 처리
            for (Player p : party.onlineMembers()) enterGame(p, party);
        }

        state = GameState.RUNNING;

        for (Player p : Bukkit.getOnlinePlayers()) {
            Msg.title(p, "<gold><bold>게임 시작!", "<yellow>목표: <white><goal>", Msg.NORMAL, Msg.p("goal", goal.displayName()));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        }
        Msg.broadcast("<yellow>이번 목표: <white><bold><goal></bold></white> <gray>(<desc>) · 난이도 <tier>",
                Msg.p("goal", goal.displayName()), Msg.p("desc", goal.description()), Msg.pm("tier", goal.tier().mini()));
        Msg.broadcast("<gray>역할은 <white><t></white>마다 교대됩니다. 역할 밖 행동은 막히고 하트 1칸이 깎입니다.",
                Msg.p("t", Msg.time(settings.rotationSeconds())));
        for (Party party : list) announceRoles(party, "<gold>내 역할", false);

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        tick();
    }

    /** 파티원을 게임에 들여보냄: 초기화(설정 시) · 생존 모드 · 파티 시작 지점 */
    private void enterGame(Player p, Party party) {
        if (settings.resetPlayersOnStart()) PlayerStates.reset(p, GameMode.SURVIVAL);
        else p.setGameMode(GameMode.SURVIVAL);
        Location spawn = party.spawn();
        if (spawn != null) {
            p.teleport(spawn);
            p.setRespawnLocation(spawn, true);
        }
        attendance.markJoined(p.getUniqueId());
    }

    // ------------------------------------------------------------------ 진행

    private void tick() {
        if (!isRunning()) return;
        elapsedSeconds++;
        secondsUntilRotate--;

        if (secondsUntilRotate == settings.rotationWarningSeconds()) warnRotation();
        if (secondsUntilRotate <= 0) rotate();

        updateBars();
        checkStateGoal();
        if (isRunning()) checkAttendance();
    }

    private void warnRotation() {
        for (Party party : activeParties()) {
            for (Player p : party.onlineMembers()) {
                Set<Role> next = rolesAfter(party, p.getUniqueId(), 1);
                Msg.send(p, "<yellow><sec>초 후 역할 교대! 다음 역할: <next>",
                        Msg.p("sec", secondsUntilRotate), Msg.pm("next", Msg.roles(next)));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
            }
        }
    }

    /** 다음 역할로 교대 (명령어로 강제 교대할 때도 사용) */
    public void rotate() {
        if (!isRunning()) return;
        rotation++;
        secondsUntilRotate = settings.rotationSeconds();
        for (Party party : activeParties()) announceRoles(party, "<yellow>역할 교대!", true);
        updateBars();
    }

    /** 파티원 모두에게 지금 역할을 알림 (타이틀 + 채팅에 파티 전체 역할) */
    private void announceRoles(Party party, String header, boolean sound) {
        String summary = roleSummary(party);
        for (Player p : party.onlineMembers()) {
            Set<Role> roles = rolesOf(party, p.getUniqueId());
            String desc = Msg.roleDescription(roles);
            Msg.title(p, header, "<roles> <gray>- <desc>", Msg.NORMAL,
                    Msg.pm("roles", Msg.roles(roles)), Msg.p("desc", desc));
            Msg.send(p, "내 역할: <roles> <gray>(<desc>)", Msg.pm("roles", Msg.roles(roles)), Msg.p("desc", desc));
            if (summary != null) Msg.send(p, "<gray>파티 역할: <summary>", Msg.pm("summary", summary));
            if (sound) p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1f);
        }
    }

    private void updateBars() {
        bars.update(activeParties(), this::rolesOf, secondsUntilRotate, settings.rotationSeconds(), goal);
    }

    /** 탈락하지 않은 파티 */
    private List<Party> activeParties() {
        return parties.parties().stream().filter(p -> !attendance.isEliminated(p.id())).toList();
    }

    /** 인벤토리·장비·위치처럼 상태로 판정하는 목표 확인 (매초, 게임 월드에 있는 파티원만) */
    private void checkStateGoal() {
        if (goal == null || !goal.checkedByState()) return;
        for (Party party : activeParties()) {
            for (Player p : party.onlineMembers()) {
                if (worlds.isGameWorld(p.getWorld()) && goal.achievedBy(p)) {
                    win(party, p);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ 접속 끊김 · 재접속

    /** 파티원 전원 부재 시간 확인 → 탈락 처리, 남은 파티 수에 따라 게임 종료 */
    private void checkAttendance() {
        int forfeit = settings.forfeitSeconds();
        for (Party party : activeParties()) {
            Attendance.Status status = attendance.tick(party.id(), !party.onlineMembers().isEmpty(), forfeit);
            if (status == Attendance.Status.ELIMINATED) {
                Msg.broadcast("<red><party>는 파티원이 모두 돌아오지 않아 탈락했습니다.", Msg.p("party", party.name()));
            } else if (status == Attendance.Status.ABSENT && forfeit > 0) {
                int left = forfeit - attendance.absentSeconds(party.id());
                if (left == 60 || left == 10) {
                    Msg.broadcast("<yellow><party> 파티원이 <sec>초 안에 돌아오지 않으면 탈락합니다.",
                            Msg.p("party", party.name()), Msg.p("sec", left));
                }
            }
        }

        List<Party> remaining = activeParties();
        if (remaining.isEmpty()) {
            Msg.broadcast("<red>모든 파티가 탈락해 게임을 끝냅니다.");
            end(true);
        } else if (remaining.size() == 1 && attendance.startingParties() >= 2) {
            finish(remaining.getFirst(), "다른 파티가 모두 탈락", null);
        }
    }

    /** 게임 중 파티원이 나갈 때 (PlayerQuitEvent, 아직 접속 목록에 남아 있는 시점) */
    public void handleQuit(Player player) {
        if (!isRunning() || !isPlaying(player)) return;
        Party party = parties.get(player);
        boolean last = party.onlineMembers().stream().allMatch(p -> p.equals(player));
        sendParty(party, player, "<yellow><name>님이 게임에서 나갔습니다.", Msg.p("name", player.getName()));

        if (last) {
            int forfeit = settings.forfeitSeconds();
            if (forfeit > 0) {
                Msg.broadcast("<yellow><party> 파티원이 모두 나갔습니다. <gray><t> 안에 아무도 돌아오지 않으면 탈락합니다.",
                        Msg.p("party", party.name()), Msg.p("t", Msg.time(forfeit)));
            }
        } else if (settings.reassignRolesOnDisconnect()) {
            // 나간 사람이 접속 목록에서 빠진 뒤 다시 나눠야 하므로 다음 틱에
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!isRunning() || attendance.isEliminated(party.id())) return;
                announceRoles(party, "<aqua>역할 재배정", true);
                updateBars();
            });
        }
    }

    /** 게임 중인 파티원이 다시 들어올 때 (PlayerJoinEvent) */
    public void handleJoin(Player player) {
        Party party = parties.get(player);
        if (party == null) return;
        if (state == GameState.ENDING) {
            if (!worlds.isGameWorld(player.getWorld()) && party.spawn() != null) player.teleport(party.spawn());
            return;
        }
        if (!isRunning()) return;

        boolean first = !attendance.hasJoined(player.getUniqueId());
        if (first) {
            enterGame(player, party);
        } else {
            if (!worlds.isGameWorld(player.getWorld()) && party.spawn() != null) player.teleport(party.spawn());
            if (player.getGameMode() == GameMode.ADVENTURE) player.setGameMode(GameMode.SURVIVAL);
        }

        sendParty(party, player, "<green><name>님이 " + (first ? "게임에 합류했습니다." : "돌아왔습니다."),
                Msg.p("name", player.getName()));
        Msg.send(player, "<green>" + (first ? "진행 중인 게임에 합류했습니다." : "게임에 복귀했습니다.")
                        + " <yellow>목표: <white><goal></white> <gray>· 경과 <t>",
                Msg.p("goal", goal.displayName()), Msg.p("t", Msg.time(elapsedSeconds)));

        if (settings.reassignRolesOnDisconnect()) announceRoles(party, "<aqua>역할 재배정", true);
        else announceTo(party, player);
        updateBars();
    }

    /** 한 사람에게만 지금 역할 알림 */
    private void announceTo(Party party, Player p) {
        Set<Role> roles = rolesOf(party, p.getUniqueId());
        Msg.title(p, "<gold>내 역할", "<roles>", Msg.NORMAL, Msg.pm("roles", Msg.roles(roles)));
        String summary = roleSummary(party);
        if (summary != null) Msg.send(p, "<gray>파티 역할: <summary>", Msg.pm("summary", summary));
    }

    /** 파티원에게 알림 (except 는 제외) */
    private static void sendParty(Party party, Player except, String text, TagResolver... resolvers) {
        for (Player p : party.onlineMembers()) {
            if (!p.equals(except)) Msg.send(p, text, resolvers);
        }
    }

    // ------------------------------------------------------------------ 종료

    public void win(Party party, Player achiever) {
        if (!isRunning() || attendance.isEliminated(party.id())) return;
        finish(party, achiever.getName() + "님이 목표 " + goal.displayName() + " 달성", achiever);
    }

    /** 우승 처리 후 축하 시간 → 대기실 귀환 */
    private void finish(Party party, String reason, Player achiever) {
        if (!isRunning()) return;
        String time = Msg.time(elapsedSeconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean mine = party.isMember(p.getUniqueId());
            Msg.title(p, mine ? "<gold><bold>우승!" : "<red>패배", "<yellow><party></yellow> <gray><reason> (<time>)", Msg.LONG,
                    Msg.p("party", party.name()), Msg.p("reason", achiever != null ? "목표 달성" : reason),
                    Msg.p("time", time));
            p.playSound(p.getLocation(), mine ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_WITHER_DEATH, 1f, 1f);
        }
        Msg.broadcast("<gold><bold><party> 우승!</bold></gold> <gray><reason> · 소요 <time>",
                Msg.p("party", party.name()), Msg.p("reason", reason), Msg.p("time", time));

        // 잠시 축하 시간 후 대기실로 귀환 (그동안 역할 제한 없음)
        cancelTask();
        bars.hideAll();
        state = GameState.ENDING;
        int delay = settings.returnDelaySeconds();
        Msg.broadcast("<gray><sec>초 후 대기실로 이동하고 야생 월드를 초기화합니다.", Msg.p("sec", delay));
        task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            task = null;
            returnToLobby(true);
        }, delay * 20L);
    }

    /** 관리자 중지: 즉시 대기실로 귀환 + 월드 초기화. @param sender null 이 아니면 중지 메시지를 전체에 알림 */
    public void stop(CommandSender sender) {
        if (sender != null && state != GameState.LOBBY) Msg.broadcast("<red>게임이 중지되었습니다.");
        end(true);
    }

    /** 서버 종료/플러그인 비활성화 시: 파일 삭제까지 동기로 처리 */
    public void shutdown() {
        end(false);
    }

    private void end(boolean asyncDelete) {
        cancelTask();
        bars.hideAll();
        returnToLobby(asyncDelete);
    }

    /** 게임에 참여했던 사람과 게임 월드에 있던 사람을 모두 대기실로 보내고 월드 삭제 */
    private void returnToLobby(boolean asyncDelete) {
        boolean hadWorld = worlds.exists();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (worlds.isGameWorld(p.getWorld()) || (state != GameState.LOBBY && parties.get(p) != null)) {
                lobby.send(p);
            }
        }
        worlds.destroy(lobby.location(), asyncDelete);
        penalties.reset();
        attendance.reset(0);
        if (hadWorld) Msg.broadcast("<green>대기실로 이동했습니다. 야생 월드는 초기화되었습니다.");
        state = GameState.LOBBY;
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
