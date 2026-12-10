package com.example.roleparty.world;

import com.example.roleparty.config.Settings;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * 게임마다 새로 만드는 야생 월드(오버월드 + 네더) 관리.
 * 이름은 "<prefix>_<시각>" 으로 매번 달라서, 이전 게임 월드가 남아 있어도 섞이지 않는다.
 * 게임이 끝나면 언로드 후 폴더를 지운다.
 */
public final class GameWorlds {

    private final Plugin plugin;
    private final Settings settings;
    private World overworld;
    private World nether;

    public GameWorlds(Plugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    public World overworld() { return overworld; }
    public World nether() { return nether; }
    public boolean exists() { return overworld != null; }

    public boolean isGameWorld(World world) {
        return world != null && (world.equals(overworld) || world.equals(nether));
    }

    private String folderPrefix() {
        return settings.gameWorldPrefix() + "_";
    }

    // ------------------------------------------------------------------ 생성 / 삭제

    /** 새 야생 월드 생성 (메인 스레드, 수 초 걸림). 실패하면 false */
    public boolean create() {
        if (exists()) destroy(null, false);
        String name = folderPrefix() + (System.currentTimeMillis() / 1000);
        long seed = ThreadLocalRandom.current().nextLong();
        long started = System.currentTimeMillis();
        try {
            overworld = createWorld(name, World.Environment.NORMAL, seed);
            nether = createWorld(name + "_nether", World.Environment.NETHER, seed);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "게임 월드 생성 실패", ex);
        }
        if (overworld == null || nether == null) {
            destroy(null, false);
            return false;
        }
        plugin.getLogger().info("게임 월드 생성: " + overworld.getName() + " (+ nether), seed=" + seed
                + ", " + (System.currentTimeMillis() - started) + "ms, 폴더=" + overworld.getWorldFolder());
        return true;
    }

    private static World createWorld(String name, World.Environment env, long seed) {
        World world = new WorldCreator(name).environment(env).seed(seed).createWorld();
        if (world != null) world.setAutoSave(false);
        return world;
    }

    /**
     * 게임 월드에 남은 플레이어를 lobby 로 옮기고 언로드 + 폴더 삭제.
     * @param lobby null 이면 기본 월드 스폰
     * @param async true 면 파일 삭제를 비동기로 (서버 종료 중에는 false)
     */
    public void destroy(Location lobby, boolean async) {
        List<World> worlds = new ArrayList<>();
        if (overworld != null) worlds.add(overworld);
        if (nether != null) worlds.add(nether);
        overworld = null;
        nether = null;
        if (worlds.isEmpty()) return;

        Location target = lobby != null ? lobby : Bukkit.getWorlds().getFirst().getSpawnLocation();
        List<Path> folders = new ArrayList<>();
        for (World w : worlds) {
            for (Player p : w.getPlayers()) p.teleport(target);
            folders.add(w.getWorldFolder().toPath());
            if (!Bukkit.unloadWorld(w, false)) {
                plugin.getLogger().warning("월드 언로드 실패: " + w.getName() + " (폴더는 다음 시작 때 정리)");
            }
        }
        if (async) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> deleteFolders(folders));
        } else {
            deleteFolders(folders);
        }
    }

    /** 플러그인 시작 시: 이전에 지우지 못한 게임 월드 폴더 정리 */
    public void cleanupLeftovers() {
        // Paper 26 은 추가 월드를 <기본월드>/dimensions/<namespace>/<이름> 에 저장한다. 예전 방식(서버 폴더 바로 아래)도 함께 확인.
        List<File> parents = new ArrayList<>();
        parents.add(Bukkit.getWorldContainer());
        File[] namespaces = new File(Bukkit.getWorlds().getFirst().getWorldFolder(), "dimensions").listFiles(File::isDirectory);
        if (namespaces != null) parents.addAll(List.of(namespaces));

        List<Path> folders = new ArrayList<>();
        for (File parent : parents) {
            File[] dirs = parent.listFiles(f -> f.isDirectory() && f.getName().startsWith(folderPrefix()));
            if (dirs == null) continue;
            for (File dir : dirs) {
                if (Bukkit.getWorld(dir.getName()) == null) folders.add(dir.toPath());
            }
        }
        if (!folders.isEmpty()) deleteFolders(folders);
    }

    private void deleteFolders(List<Path> folders) {
        // 안전장치: 게임 월드 이름 규칙에 맞는 폴더만 지운다 (대기실·본 월드 보호)
        WorldFiles.delete(folders,
                f -> f.getFileName() != null && f.getFileName().toString().startsWith(folderPrefix()),
                plugin.getLogger());
    }

    // ------------------------------------------------------------------ 위치 계산

    /**
     * index 번째 파티의 시작 지점: 스폰을 중심으로 원 위에 고르게 배치.
     * 바다·용암 위면 같은 방향으로 32블럭씩 최대 12번 밀어 육지를 찾는다.
     */
    public Location partySpawn(int index, int total, double distance) {
        World world = overworld;
        Location center = world.getSpawnLocation();
        double angle = 2 * Math.PI * index / total;
        double x = center.getX() + Math.cos(angle) * distance;
        double z = center.getZ() + Math.sin(angle) * distance;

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

    /** 게임 오버월드 ↔ 게임 네더 포탈 목적지 (8:1). 게임 월드가 아니면 null. 주변 포탈 검색/생성은 서버가 처리 */
    public Location netherPortalTarget(Location from) {
        World target;
        double scale;
        if (from.getWorld().equals(overworld)) {
            target = nether;
            scale = 1.0 / 8.0;
        } else if (from.getWorld().equals(nether)) {
            target = overworld;
            scale = 8.0;
        } else {
            return null;
        }
        if (target == null) return null;
        double y = Math.clamp(from.getY(), target.getMinHeight() + 1, target.getMinHeight() + target.getLogicalHeight() - 2);
        return new Location(target, from.getX() * scale, y, from.getZ() * scale, from.getYaw(), from.getPitch());
    }
}
