package com.example.roleparty.config;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;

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
    public static final String COUNTDOWN_SECONDS = "countdown-seconds";
    public static final String SPAWN_DISTANCE = "spawn-distance";
    public static final String RESET_PLAYERS_ON_START = "reset-players-on-start";
    public static final String SET_DAY_ON_START = "set-day-on-start";
    public static final String RETURN_DELAY_SECONDS = "return-delay-seconds";
    public static final String GAME_WORLD_PREFIX = "game-world-prefix";
    public static final String LOBBY_COLOSSEUM = "lobby.colosseum";
    public static final String LOBBY_WORLD_NAME = "lobby.world-name";
    public static final String LOBBY_GAMEMODE = "lobby.gamemode";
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

    public int partySize() { return Math.max(1, c().getInt(PARTY_SIZE, 3)); }

    public boolean requireFullParty() { return c().getBoolean(REQUIRE_FULL_PARTY, true); }

    // ------------------------------------------------------------------ 역할 교대 · 페널티

    public int rotationSeconds() { return Math.max(10, c().getInt(ROTATION_SECONDS, 180)); }

    public int rotationWarningSeconds() { return c().getInt(ROTATION_WARNING_SECONDS, 10); }

    public double penaltyDamage() { return c().getDouble(PENALTY_DAMAGE, 2.0); }

    public double penaltyMinHealth() { return c().getDouble(PENALTY_MIN_HEALTH, 1.0); }

    public long penaltyCooldownMs() { return c().getLong(PENALTY_COOLDOWN_MS, 1000); }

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

    public GameMode lobbyGameMode() {
        try {
            return GameMode.valueOf(c().getString(LOBBY_GAMEMODE, "ADVENTURE").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return GameMode.ADVENTURE;
        }
    }

    /** /game setlobby 로 저장한 위치. 없거나 월드가 사라졌으면 null */
    public Location savedLobby() {
        try {
            Location loc = c().getLocation(LOBBY_LOCATION);
            return loc != null && loc.getWorld() != null ? loc : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public void saveLobby(Location location) {
        set(LOBBY_LOCATION, location);
    }
}
