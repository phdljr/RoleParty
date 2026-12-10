package com.example.roleparty;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 게임 진행: 시작 카운트다운 → 진행(역할 교대·보스바·목표 체크) → 우승/중지 */
public final class GameManager {

    /** LOBBY 대기 · COUNTDOWN 월드 생성/카운트다운 · RUNNING 진행 · ENDING 우승 후 귀환 대기 */
    public enum State { LOBBY, COUNTDOWN, RUNNING, ENDING }

    private final RolePartyPlugin plugin;
    private final PartyManager parties;
    private final GameWorlds worlds;

    private State state = State.LOBBY;
    private Goal goal;
    private int rotation;
    private int secondsUntilRotate;
    private int elapsedSeconds;
    private BukkitTask task;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Long> lastPenalty = new HashMap<>();

    GameManager(RolePartyPlugin plugin, PartyManager parties, GameWorlds worlds) {
        this.plugin = plugin;
        this.parties = parties;
        this.worlds = worlds;
    }

    public GameWorlds worlds() { return worlds; }

    /** 대기실 위치: /game setlobby 로 저장한 곳, 없으면 기본 월드 스폰 */
    public Location lobby() {
        try {
            Location loc = plugin.getConfig().getLocation("lobby.location");
            if (loc != null && loc.getWorld() != null) return loc;
        } catch (IllegalArgumentException ignored) {
            // 저장된 월드가 없어진 경우
        }
        return Bukkit.getWorlds().getFirst().getSpawnLocation().add(0.5, 0, 0.5);
    }

    public boolean isLobbyWorld(World world) {
        return world != null && world.equals(lobby().getWorld());
    }

    public void setLobby(Location location) {
        plugin.getConfig().set("lobby.location", location);
        plugin.saveConfig();
    }

    /** 대기실 게임모드 (config lobby.gamemode, 기본 ADVENTURE) */
    public GameMode lobbyGameMode() {
        try {
            return GameMode.valueOf(plugin.getConfig().getString("lobby.gamemode", "ADVENTURE").toUpperCase());
        } catch (IllegalArgumentException ex) {
            return GameMode.ADVENTURE;
        }
    }

    /** 플레이어를 대기실로 보내고 상태 초기화 */
    public void sendToLobby(Player p) {
        resetPlayer(p, lobbyGameMode());
        p.setRespawnLocation(null);
        p.teleport(lobby());
    }

    public State state() { return state; }
    public Goal goal() { return goal; }
    public boolean isRunning() { return state == State.RUNNING; }
    public int secondsUntilRotate() { return secondsUntilRotate; }
    public int elapsedSeconds() { return elapsedSeconds; }

    private int rotationSeconds() { return Math.max(10, plugin.getConfig().getInt("role-rotation-seconds", 180)); }

    /** 게임 중인 파티원이면 현재 역할, 아니면 null (= 제한 없음) */
    public Set<Role> rolesOf(Player player) {
        if (!isRunning()) return null;
        Party party = parties.get(player);
        return party == null ? null : party.rolesOf(player.getUniqueId(), rotation);
    }

    // ------------------------------------------------------------------ 시작

    public void start(CommandSender sender, Goal forcedGoal) {
        if (state != State.LOBBY) {
            Msg.send(sender, "<red>이미 게임이 진행 중입니다.");
            return;
        }
        List<Party> list = parties.parties();
        if (list.isEmpty()) {
            Msg.send(sender, "<red>파티가 없습니다. <white>/party create</white> 로 먼저 파티를 만드세요.");
            return;
        }
        boolean requireFull = plugin.getConfig().getBoolean("require-full-party", true);
        for (Party party : list) {
            int online = party.onlineMembers().size() + party.dummyCount();
            if (online != party.size()) {
                Msg.send(sender, "<red><party>에 접속하지 않은 파티원이 있습니다.", Msg.p("party", party.name()));
                return;
            }
            if (requireFull && party.size() < parties.maxSize()) {
                Msg.send(sender, "<red><party> 인원이 부족합니다 (<n>/<max>). 테스트라면 config 의 require-full-party 를 false 로.",
                        Msg.p("party", party.name()), Msg.p("n", "" + party.size()), Msg.p("max", "" + parties.maxSize()));
                return;
            }
        }

        state = State.COUNTDOWN;
        Goal[] goals = Goal.values();
        Goal chosen = forcedGoal != null ? forcedGoal : goals[ThreadLocalRandom.current().nextInt(goals.length)];

        Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<yellow>새 야생 월드를 만드는 중입니다... <gray>(잠시 서버가 멈출 수 있습니다)"));
        // 메시지가 먼저 전송되도록 다음 틱에 생성
        task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (state != State.COUNTDOWN) return;
            if (!worlds.create()) {
                state = State.LOBBY;
                Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<red>야생 월드 생성에 실패했습니다. 서버 로그를 확인하세요."));
                return;
            }
            startCountdown(chosen);
        }, 2L);
    }

    private void startCountdown(Goal chosen) {
        int[] count = {Math.max(1, plugin.getConfig().getInt("countdown-seconds", 5))};
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (count[0] > 0) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.showTitle(Title.title(Msg.mm("<gold>" + count[0]), Msg.mm("<gray>게임 시작까지"),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ZERO)));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
                }
                count[0]--;
            } else {
                task.cancel();
                begin(chosen);
            }
        }, 0L, 20L);
    }

    private void begin(Goal chosen) {
        goal = chosen;
        rotation = 0;
        elapsedSeconds = 0;
        secondsUntilRotate = rotationSeconds();
        lastPenalty.clear();

        World world = worlds.overworld();
        if (plugin.getConfig().getBoolean("set-day-on-start", true)) {
            world.setTime(1000);
            world.setStorm(false);
            world.setThundering(false);
        }

        List<Party> list = parties.parties();
        Location center = world.getSpawnLocation();
        double distance = plugin.getConfig().getDouble("spawn-distance", 500);
        boolean reset = plugin.getConfig().getBoolean("reset-players-on-start", true);

        for (int i = 0; i < list.size(); i++) {
            Party party = list.get(i);
            double angle = 2 * Math.PI * i / list.size();
            Location spawn = safeSurface(world, center.getX() + Math.cos(angle) * distance,
                    center.getZ() + Math.sin(angle) * distance, angle);
            party.setSpawn(spawn);

            for (Player p : party.onlineMembers()) {
                if (reset) resetPlayer(p, GameMode.SURVIVAL);
                else p.setGameMode(GameMode.SURVIVAL);
                p.teleport(spawn);
                p.setRespawnLocation(spawn, true);
            }
        }

        state = State.RUNNING;

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(Msg.mm("<gold><bold>게임 시작!"), Msg.mm("<yellow>목표: <white>" + goal.displayName()),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        }
        Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<yellow>이번 목표: <white><bold>" + goal.displayName()
                + "</bold></white> <gray>(" + goal.description() + ")"));
        Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<gray>역할은 <white>" + Msg.time(rotationSeconds())
                + "</white>마다 교대됩니다. 역할 밖 행동은 막히고 하트 1칸이 깎입니다."));
        for (Party party : list) announceRoles(party, false);

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        tick();
    }

    /** 바다·용암 위가 아닌 지표면을 찾는다 (같은 방향으로 32블럭씩 최대 12번 이동) */
    private static Location safeSurface(World world, double x, double z, double angle) {
        Location fallback = null;
        for (int step = 0; step < 12; step++) {
            int bx = (int) Math.round(x + Math.cos(angle) * 32 * step);
            int bz = (int) Math.round(z + Math.sin(angle) * 32 * step);
            var top = world.getHighestBlockAt(bx, bz);
            Location loc = new Location(world, bx + 0.5, top.getY() + 1, bz + 0.5);
            if (fallback == null) fallback = loc;
            if (!top.isLiquid()) return loc;
        }
        return fallback;
    }

    private void resetPlayer(Player p, GameMode mode) {
        p.getInventory().clear();
        p.getEnderChest().clear();
        p.setGameMode(mode);
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(max != null ? max.getValue() : 20.0);
        p.setFoodLevel(20);
        p.setSaturation(5f);
        p.setExp(0f);
        p.setLevel(0);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        for (PotionEffect effect : p.getActivePotionEffects()) p.removePotionEffect(effect.getType());
    }

    // ------------------------------------------------------------------ 진행

    private void tick() {
        if (!isRunning()) return;
        elapsedSeconds++;
        secondsUntilRotate--;

        int warn = plugin.getConfig().getInt("rotation-warning-seconds", 10);
        if (secondsUntilRotate == warn) {
            for (Party party : parties.parties()) {
                for (Player p : party.onlineMembers()) {
                    Set<Role> next = party.rolesOf(p.getUniqueId(), rotation + 1);
                    Msg.send(p, "<yellow><sec>초 후 역할 교대! 다음 역할: <next>",
                            Msg.p("sec", "" + warn), Msg.pm("next", Msg.roles(next)));
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
                }
            }
        }
        if (secondsUntilRotate <= 0) rotate();

        updateBars();
        checkInventoryGoal();
    }

    /** 다음 역할로 교대 (명령어로 강제 교대할 때도 사용) */
    public void rotate() {
        if (!isRunning()) return;
        rotation++;
        secondsUntilRotate = rotationSeconds();
        for (Party party : parties.parties()) announceRoles(party, true);
        updateBars();
    }

    private void announceRoles(Party party, boolean rotated) {
        for (Player p : party.onlineMembers()) {
            Set<Role> roles = party.rolesOf(p.getUniqueId(), rotation);
            String desc = String.join(" / ", roles.stream().map(Role::description).toList());
            p.showTitle(Title.title(
                    Msg.mm(rotated ? "<yellow>역할 교대!" : "<gold>내 역할"),
                    Msg.mm(Msg.roles(roles) + " <gray>- " + desc),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))));
            Msg.send(p, "내 역할: <roles> <gray>(<desc>)", Msg.pm("roles", Msg.roles(roles)), Msg.p("desc", desc));
            if (rotated) p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1f);
        }
    }

    private void updateBars() {
        float progress = Math.clamp((float) secondsUntilRotate / rotationSeconds(), 0f, 1f);
        for (Party party : parties.parties()) {
            for (Player p : party.onlineMembers()) {
                Set<Role> roles = party.rolesOf(p.getUniqueId(), rotation);
                Component name = Msg.mm("내 역할: " + Msg.roles(roles)
                        + " <dark_gray>|</dark_gray> <gray>교대까지 <white>" + Msg.time(secondsUntilRotate)
                        + "</white> <dark_gray>|</dark_gray> <yellow>목표: <white>" + goal.displayName());
                BossBar.Color color = roles.isEmpty() ? BossBar.Color.WHITE : roles.iterator().next().barColor();
                BossBar bar = bars.computeIfAbsent(p.getUniqueId(),
                        id -> BossBar.bossBar(name, progress, color, BossBar.Overlay.PROGRESS));
                bar.name(name);
                bar.progress(progress);
                bar.color(color);
                p.showBossBar(bar);
            }
        }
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

    // ------------------------------------------------------------------ 페널티

    /** 역할 밖 행동 페널티: 쿨타임 내 중복 무시, min-health 아래로는 깎지 않음 */
    public void penalize(Player p, Role required) {
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getLong("penalty.cooldown-ms", 1000);
        Long last = lastPenalty.get(p.getUniqueId());
        if (last != null && now - last < cooldown) return;
        lastPenalty.put(p.getUniqueId(), now);

        double damage = plugin.getConfig().getDouble("penalty.damage", 2.0);
        double minHealth = plugin.getConfig().getDouble("penalty.min-health", 1.0);
        double health = p.getHealth();
        if (health > minHealth) {
            p.setHealth(Math.max(minHealth, health - damage));
            p.playHurtAnimation(0f);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 1f, 1f);

        Set<Role> mine = rolesOf(p);
        p.sendActionBar(Msg.mm("<red>✖ 역할 위반!</red> <gray>이 행동은 <role> 담당 · 내 역할: <mine>",
                Msg.pm("role", required.mini()), Msg.pm("mine", Msg.roles(mine == null ? Set.of() : mine))));
    }

    // ------------------------------------------------------------------ 종료

    public void win(Party party, Player achiever) {
        if (!isRunning()) return;
        String time = Msg.time(elapsedSeconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean mine = party.members().contains(p.getUniqueId());
            p.showTitle(Title.title(
                    Msg.mm(mine ? "<gold><bold>우승!" : "<red>패배"),
                    Msg.mm("<yellow><party></yellow> <gray>목표 달성 (<time>)",
                            Msg.p("party", party.name()), Msg.p("time", time)),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(5), Duration.ofSeconds(1))));
            p.playSound(p.getLocation(), mine ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_WITHER_DEATH,
                    1f, 1f);
        }
        Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<gold><bold><party> 우승!</bold></gold> <gray><player>님이 목표 <white><goal></white> 달성 · 소요 <time>",
                Msg.p("party", party.name()), Msg.p("player", achiever.getName()),
                Msg.p("goal", goal.displayName()), Msg.p("time", time)));

        // 잠시 축하 시간 후 대기실로 귀환 (그동안 역할 제한 없음)
        cancelTask();
        hideBars();
        state = State.ENDING;
        int delay = Math.max(0, plugin.getConfig().getInt("return-delay-seconds", 10));
        Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<gray><sec>초 후 대기실로 이동하고 야생 월드를 초기화합니다.",
                Msg.p("sec", "" + delay)));
        task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            task = null;
            returnToLobby(true);
        }, delay * 20L);
    }

    /** 관리자 중지: 즉시 대기실로 귀환 + 월드 초기화. @param sender null 이 아니면 중지 메시지를 전체에 알림 */
    public void stop(CommandSender sender) {
        if (sender != null && state != State.LOBBY) {
            Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<red>게임이 중지되었습니다."));
        }
        cancelTask();
        hideBars();
        returnToLobby(true);
    }

    /** 서버 종료/플러그인 비활성화 시: 파일 삭제까지 동기로 처리 */
    public void shutdown() {
        cancelTask();
        hideBars();
        returnToLobby(false);
    }

    /** 게임에 참여했던 사람과 게임 월드에 있던 사람을 모두 대기실로 보내고 월드 삭제 */
    private void returnToLobby(boolean async) {
        boolean hadWorld = worlds.exists();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (worlds.isGameWorld(p.getWorld()) || (state != State.LOBBY && parties.get(p) != null)) {
                sendToLobby(p);
            }
        }
        worlds.destroy(lobby(), async);
        lastPenalty.clear();
        if (hadWorld) {
            Bukkit.broadcast(Msg.mm(Msg.PREFIX + "<green>대기실로 이동했습니다. 야생 월드는 초기화되었습니다."));
        }
        state = State.LOBBY;
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void hideBars() {
        for (Map.Entry<UUID, BossBar> e : bars.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) p.hideBossBar(e.getValue());
        }
        bars.clear();
    }
}
