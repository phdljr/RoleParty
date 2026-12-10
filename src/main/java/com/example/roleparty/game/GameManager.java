package com.example.roleparty.game;

import com.example.roleparty.config.Settings;
import com.example.roleparty.lobby.LobbyService;
import com.example.roleparty.party.Party;
import com.example.roleparty.party.PartyManager;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.PlayerStates;
import com.example.roleparty.world.GameWorlds;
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
import java.util.concurrent.ThreadLocalRandom;

/**
 * 게임 진행 상태 머신
 * LOBBY → (start) → COUNTDOWN: 야생 월드 생성 + 카운트다운 → RUNNING: 역할 교대·목표 체크
 *       → (win) → ENDING: 축하 후 → LOBBY: 대기실 귀환 + 월드 삭제
 */
public final class GameManager {

    private final Plugin plugin;
    private final Settings settings;
    private final PartyManager parties;
    private final GameWorlds worlds;
    private final LobbyService lobby;
    private final PenaltyService penalties;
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

    /** 진행 중(RUNNING/ENDING)인 게임의 파티원인지 */
    public boolean isPlaying(Player player) {
        return state.inProgress() && parties.get(player) != null;
    }

    /** 게임 중인 파티원이면 현재 역할, 아니면 null (= 제한 없음) */
    public Set<Role> rolesOf(Player player) {
        if (!isRunning()) return null;
        Party party = parties.get(player);
        return party == null ? null : party.rolesOf(player.getUniqueId(), rotation);
    }

    public void penalize(Player player, Role required) {
        Set<Role> current = rolesOf(player);
        penalties.penalize(player, required, current == null ? Set.of() : current);
    }

    // ------------------------------------------------------------------ 시작

    public void start(CommandSender sender, Goal forcedGoal) {
        if (state != GameState.LOBBY) {
            Msg.send(sender, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        if (!partiesReady(sender)) return;

        state = GameState.COUNTDOWN;
        Goal[] goals = Goal.values();
        Goal chosen = forcedGoal != null ? forcedGoal : goals[ThreadLocalRandom.current().nextInt(goals.length)];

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

    private boolean partiesReady(CommandSender sender) {
        List<Party> list = parties.parties();
        if (list.isEmpty()) {
            Msg.send(sender, "<red>파티가 없습니다. <white>/party create</white> 로 먼저 파티를 만드세요.");
            return false;
        }
        for (Party party : list) {
            if (party.onlineMembers().size() + party.dummyCount() != party.size()) {
                Msg.send(sender, "<red><party>에 접속하지 않은 파티원이 있습니다.", Msg.p("party", party.name()));
                return false;
            }
            if (settings.requireFullParty() && party.size() < parties.maxSize()) {
                Msg.send(sender, "<red><party> 인원이 부족합니다 (<n>/<max>). 테스트라면 config 의 require-full-party 를 false 로.",
                        Msg.p("party", party.name()), Msg.p("n", party.size()), Msg.p("max", parties.maxSize()));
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
        for (int i = 0; i < list.size(); i++) {
            Party party = list.get(i);
            Location spawn = worlds.partySpawn(i, list.size(), settings.spawnDistance());
            party.setSpawn(spawn);
            for (Player p : party.onlineMembers()) {
                if (settings.resetPlayersOnStart()) PlayerStates.reset(p, GameMode.SURVIVAL);
                else p.setGameMode(GameMode.SURVIVAL);
                p.teleport(spawn);
                p.setRespawnLocation(spawn, true);
            }
        }

        state = GameState.RUNNING;

        for (Player p : Bukkit.getOnlinePlayers()) {
            Msg.title(p, "<gold><bold>게임 시작!", "<yellow>목표: <white><goal>", Msg.NORMAL, Msg.p("goal", goal.displayName()));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        }
        Msg.broadcast("<yellow>이번 목표: <white><bold><goal></bold></white> <gray>(<desc>)",
                Msg.p("goal", goal.displayName()), Msg.p("desc", goal.description()));
        Msg.broadcast("<gray>역할은 <white><t></white>마다 교대됩니다. 역할 밖 행동은 막히고 하트 1칸이 깎입니다.",
                Msg.p("t", Msg.time(settings.rotationSeconds())));
        for (Party party : list) announceRoles(party, false);

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        tick();
    }

    // ------------------------------------------------------------------ 진행

    private void tick() {
        if (!isRunning()) return;
        elapsedSeconds++;
        secondsUntilRotate--;

        if (secondsUntilRotate == settings.rotationWarningSeconds()) warnRotation();
        if (secondsUntilRotate <= 0) rotate();

        updateBars();
        checkInventoryGoal();
    }

    private void warnRotation() {
        for (Party party : parties.parties()) {
            for (Player p : party.onlineMembers()) {
                Set<Role> next = party.rolesOf(p.getUniqueId(), rotation + 1);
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
        for (Party party : parties.parties()) announceRoles(party, true);
        updateBars();
    }

    private void announceRoles(Party party, boolean rotated) {
        for (Player p : party.onlineMembers()) {
            Set<Role> roles = party.rolesOf(p.getUniqueId(), rotation);
            String desc = String.join(" / ", roles.stream().map(Role::description).toList());
            Msg.title(p, rotated ? "<yellow>역할 교대!" : "<gold>내 역할", "<roles> <gray>- <desc>", Msg.NORMAL,
                    Msg.pm("roles", Msg.roles(roles)), Msg.p("desc", desc));
            Msg.send(p, "내 역할: <roles> <gray>(<desc>)", Msg.pm("roles", Msg.roles(roles)), Msg.p("desc", desc));
            if (rotated) p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1f);
        }
    }

    private void updateBars() {
        bars.update(parties.parties(), rotation, secondsUntilRotate, settings.rotationSeconds(), goal);
    }

    private void checkInventoryGoal() {
        if (goal == null || goal.inventoryItem() == null) return;
        for (Party party : parties.parties()) {
            for (Player p : party.onlineMembers()) {
                if (p.getInventory().contains(goal.inventoryItem())) {
                    win(party, p);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ 종료

    public void win(Party party, Player achiever) {
        if (!isRunning()) return;
        String time = Msg.time(elapsedSeconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean mine = party.isMember(p.getUniqueId());
            Msg.title(p, mine ? "<gold><bold>우승!" : "<red>패배", "<yellow><party></yellow> <gray>목표 달성 (<time>)", Msg.LONG,
                    Msg.p("party", party.name()), Msg.p("time", time));
            p.playSound(p.getLocation(), mine ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_WITHER_DEATH, 1f, 1f);
        }
        Msg.broadcast("<gold><bold><party> 우승!</bold></gold> <gray><player>님이 목표 <white><goal></white> 달성 · 소요 <time>",
                Msg.p("party", party.name()), Msg.p("player", achiever.getName()),
                Msg.p("goal", goal.displayName()), Msg.p("time", time));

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
        if (hadWorld) Msg.broadcast("<green>대기실로 이동했습니다. 야생 월드는 초기화되었습니다.");
        state = GameState.LOBBY;
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /** 파티원의 현재 역할 (사이드바 등 표시용, 더미 포함) */
    public Set<Role> rolesOf(Party party, UUID member) {
        return party.rolesOf(member, rotation);
    }
}
