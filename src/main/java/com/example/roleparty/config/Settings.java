package com.example.roleparty.config;

import com.example.roleparty.game.RoleAssignment;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * config.yml 접근 창구. 키 이름과 기본값·범위 보정을 한 곳에 모은다.
 * 값은 매번 현재 설정에서 읽으므로 {@link #reload()} / {@link #set} 후 바로 반영된다.
 */
public final class Settings implements SettingStore {

    // ------------------------------------------------------------------ 키 (config.yml 경로)

    public static final String PARTY_SIZE = "party-size";
    public static final String REQUIRE_FULL_PARTY = "require-full-party";
    public static final String ROTATION_SECONDS = "role-rotation-seconds";
    public static final String ROTATION_WARNING_SECONDS = "rotation-warning-seconds";
    public static final String PENALTY_DAMAGE = "penalty.damage";
    public static final String PENALTY_MIN_HEALTH = "penalty.min-health";
    public static final String PENALTY_COOLDOWN_MS = "penalty.cooldown-ms";
    public static final String PENALTY_CAN_KILL = "penalty.can-kill";
    public static final String PENALTY_WHOLE_PARTY = "penalty.whole-party";
    /** 꺼 둔 목표 목록 (새 목표는 자동으로 켜짐) */
    public static final String GOALS_DISABLED = "goals.disabled";
    /** 예전 버전의 켜진 목표 목록 (읽기만 하고, 저장할 때 goals.disabled 로 바꿈) */
    public static final String GOALS_ENABLED = "goals.enabled";
    public static final String DISCONNECT_REASSIGN = "disconnect.reassign-roles";
    public static final String DISCONNECT_FORFEIT_SECONDS = "disconnect.forfeit-seconds";
    public static final String SHOW_ROLES_TO_ALL = "show-roles-to-all";
    public static final String ROLES_EXTRA_MEMBERS = "roles.extra-members";
    public static final String PLAYER_START_ENABLED = "player-start.enabled";
    public static final String PLAYER_START_MIN_PARTIES = "player-start.min-parties";

    /** goals.enabled 를 쓰던 시절에 있던 목표 10개 */
    private static final List<String> LEGACY_GOALS = List.of("DIAMOND", "IRON_GOLEM", "ENTER_NETHER", "VILLAGER_TRADE",
            "BLAZE_ROD", "CAKE", "ENDER_PEARL", "TAME_WOLF", "IRON_ARMOR", "ENCHANT");
    public static final String COUNTDOWN_SECONDS = "countdown-seconds";
    public static final String SPAWN_DISTANCE = "spawn-distance";
    public static final String RESET_PLAYERS_ON_START = "reset-players-on-start";
    public static final String SET_DAY_ON_START = "set-day-on-start";
    public static final String RETURN_DELAY_SECONDS = "return-delay-seconds";
    public static final String GAME_WORLD_PREFIX = "game-world-prefix";
    public static final String LOBBY_COLOSSEUM = "lobby.colosseum";
    public static final String LOBBY_WORLD_NAME = "lobby.world-name";
    public static final String LOBBY_GAMEMODE = "lobby.gamemode";
    public static final String LOBBY_PVP = "lobby.pvp";
    public static final String LOBBY_LOCATION = "lobby.location";

    private final JavaPlugin plugin;

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration c() {
        return plugin.getConfig();
    }

    public void reload() {
        plugin.reloadConfig();
    }

    /** 값을 바꾸고 config.yml 에 바로 저장 */
    @Override
    public void set(String path, Object value) {
        c().set(path, value);
        plugin.saveConfig();
    }

    /** 플러그인에 들어 있는 기본 config.yml 의 값 (없으면 null) */
    @Override
    public Object defaultValue(String path) {
        Configuration defaults = c().getDefaults();
        return defaults == null ? null : defaults.get(path);
    }

    // ------------------------------------------------------------------ 파티

    /** 1~9명 (사이드바·메뉴에 다 보이는 인원) */
    public int partySize() { return Math.clamp(c().getInt(PARTY_SIZE, 3), 1, 9); }

    public boolean requireFullParty() { return c().getBoolean(REQUIRE_FULL_PARTY, true); }

    // ------------------------------------------------------------------ 역할 교대 · 페널티

    public int rotationSeconds() { return Math.max(10, c().getInt(ROTATION_SECONDS, 180)); }

    public int rotationWarningSeconds() { return c().getInt(ROTATION_WARNING_SECONDS, 10); }

    /** 파티원이 3명보다 많을 때 남는 인원 처리 (SHARE: 역할 나눠 맡기 / SUPPORT: 남는 사람은 지원) */
    public RoleAssignment.Mode extraMembersMode() {
        try {
            return RoleAssignment.Mode.valueOf(c().getString(ROLES_EXTRA_MEMBERS, "SHARE").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return RoleAssignment.Mode.SHARE;
        }
    }

    public double penaltyDamage() { return c().getDouble(PENALTY_DAMAGE, 2.0); }

    public double penaltyMinHealth() { return c().getDouble(PENALTY_MIN_HEALTH, 1.0); }

    public long penaltyCooldownMs() { return c().getLong(PENALTY_COOLDOWN_MS, 1000); }

    /** true 면 페널티로 체력이 0 이 되어 죽을 수 있음 (min-health 무시) */
    public boolean penaltyCanKill() { return c().getBoolean(PENALTY_CAN_KILL, false); }

    /** true 면 위반한 사람의 파티원 전체가 페널티를 받음 */
    public boolean penaltyWholeParty() { return c().getBoolean(PENALTY_WHOLE_PARTY, true); }

    // ------------------------------------------------------------------ 목표

    /**
     * 무작위 후보에서 뺀 목표 이름 목록. 설정이 없으면 null (= 전부 켜짐).
     * 예전 버전의 goals.enabled(켜진 목록)만 있으면, 그때 있던 10개 중 빠진 것을 꺼진 것으로 본다
     * (그 뒤에 추가된 목표는 켜진 상태).
     */
    public List<String> disabledGoalNames() {
        // 기본값(jar 의 config)은 무시하고 실제 파일에 적힌 값만 본다
        if (c().contains(GOALS_DISABLED, true)) return c().getStringList(GOALS_DISABLED);
        if (!c().contains(GOALS_ENABLED, true)) return null;
        return legacyDisabled(c().getStringList(GOALS_ENABLED));
    }

    /** 꺼 둔 목표 저장 (예전 goals.enabled 키는 지움) */
    public void saveDisabledGoals(List<String> names) {
        c().set(GOALS_ENABLED, null);
        set(GOALS_DISABLED, names);
    }

    /** 예전 버전(목표 10개)의 goals.enabled 목록 → 꺼진 목표 목록 */
    static List<String> legacyDisabled(List<String> enabled) {
        Set<String> on = new HashSet<>();
        for (String name : enabled) on.add(name.trim().toUpperCase(Locale.ROOT));
        List<String> disabled = new ArrayList<>();
        for (String name : LEGACY_GOALS) if (!on.contains(name)) disabled.add(name);
        return disabled;
    }

    // ------------------------------------------------------------------ 접속 끊김

    /** true 면 게임 중 나간 파티원의 역할을 접속 중인 파티원에게 다시 나눠 줌 */
    public boolean reassignRolesOnDisconnect() { return c().getBoolean(DISCONNECT_REASSIGN, true); }

    /** 파티원 전원이 이 시간(초) 넘게 접속하지 않으면 탈락. 0 이면 탈락 없음 */
    public int forfeitSeconds() { return Math.max(0, c().getInt(DISCONNECT_FORFEIT_SECONDS, 300)); }

    // ------------------------------------------------------------------ 표시

    /** true 면 이름표·탭 목록에 역할을 모든 사람에게 표시, false 면 같은 파티원에게만 */
    public boolean showRolesToAll() { return c().getBoolean(SHOW_ROLES_TO_ALL, true); }

    // ------------------------------------------------------------------ 플레이어 시작

    /** true 면 파티장이 '준비'하고 모든 파티가 준비되면 관리자 없이 시작 */
    public boolean playerStartEnabled() { return c().getBoolean(PLAYER_START_ENABLED, true); }

    /** 플레이어 시작에 필요한 최소 파티 수 */
    public int playerStartMinParties() { return Math.max(1, c().getInt(PLAYER_START_MIN_PARTIES, 1)); }

    // ------------------------------------------------------------------ 게임 진행

    public int countdownSeconds() { return Math.max(1, c().getInt(COUNTDOWN_SECONDS, 5)); }

    public double spawnDistance() { return c().getDouble(SPAWN_DISTANCE, 500); }

    public boolean resetPlayersOnStart() { return c().getBoolean(RESET_PLAYERS_ON_START, true); }

    public boolean setDayOnStart() { return c().getBoolean(SET_DAY_ON_START, true); }

    public int returnDelaySeconds() { return Math.max(0, c().getInt(RETURN_DELAY_SECONDS, 10)); }

    public String gameWorldPrefix() { return c().getString(GAME_WORLD_PREFIX, "roleparty_game"); }

    // ------------------------------------------------------------------ 대기실

    public boolean colosseumLobby() { return c().getBoolean(LOBBY_COLOSSEUM, true); }

    public String lobbyWorldName() { return c().getString(LOBBY_WORLD_NAME, "roleparty_lobby"); }

    /** true 면 대기실에서 플레이어끼리 공격 가능 (그 외 피해는 계속 없음) */
    public boolean lobbyPvp() { return c().getBoolean(LOBBY_PVP, false); }

    public GameMode lobbyGameMode() {
        try {
            return GameMode.valueOf(c().getString(LOBBY_GAMEMODE, "ADVENTURE").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return GameMode.ADVENTURE;
        }
    }

    /**
     * /game setlobby 로 저장한 위치. 없거나 월드가 아직/더 이상 없으면 null.
     * Location 객체로 저장하면 config 를 읽는 순간 월드가 로드돼 있어야 해서 (대기실 월드는 나중에 로드됨)
     * 월드 이름과 좌표를 일반 값으로 저장하고 필요할 때 해석한다.
     */
    public Location savedLobby() {
        ConfigurationSection sec = c().getConfigurationSection(LOBBY_LOCATION);
        if (sec == null) return null;
        World world = null;
        String key = sec.getString("world_key");
        if (key != null) {
            NamespacedKey nk = NamespacedKey.fromString(key);
            if (nk != null) world = Bukkit.getWorld(nk);
        }
        String name = sec.getString("world");
        if (world == null && name != null) world = Bukkit.getWorld(name);
        if (world == null) return null;
        return new Location(world, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"),
                (float) sec.getDouble("yaw"), (float) sec.getDouble("pitch"));
    }

    public void saveLobby(Location location) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("world", location.getWorld().getName());
        map.put("world_key", location.getWorld().getKey().toString());
        map.put("x", location.getX());
        map.put("y", location.getY());
        map.put("z", location.getZ());
        map.put("yaw", (double) location.getYaw());
        map.put("pitch", (double) location.getPitch());
        set(LOBBY_LOCATION, map);
    }

    /**
     * 예전 버전이 Location 객체(==: org.bukkit.Location)로 저장한 config.yml 을 일반 값 형식으로 바꾼다.
     * config 를 처음 읽기 전에 호출해야 한다 (읽을 때 월드가 없으면 오류가 나므로).
     */
    public void migrateLegacyLocation() {
        File file = new File(plugin.getDataFolder(), "config.yml");
        if (!file.isFile()) return;
        try {
            String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            String fixed = stripLegacyLocationTags(text);
            if (!fixed.equals(text)) {
                Files.writeString(file.toPath(), fixed, StandardCharsets.UTF_8);
                plugin.getLogger().info("config.yml 의 대기실 위치를 새 저장 형식으로 변환했습니다.");
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("config.yml 변환 실패: " + ex.getMessage());
        }
    }

    /** "==: org.bukkit.Location" 줄을 지워 Location 객체를 일반 값 묶음으로 바꾼다 */
    static String stripLegacyLocationTags(String yaml) {
        return yaml.replaceAll("(?m)^[ \\t]*==:[ \\t]*org\\.bukkit\\.Location[ \\t]*\\r?\\n", "");
    }
}
