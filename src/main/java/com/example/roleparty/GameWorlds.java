package com.example.roleparty;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * 게임마다 새로 만드는 야생 월드(오버월드 + 네더) 관리.
 * 이름은 "<prefix>_<시각>" 으로 매번 달라서, 이전 게임 월드가 남아 있어도 섞이지 않는다.
 * 게임이 끝나면 언로드 후 폴더를 지운다.
 */
public final class GameWorlds {

    private final RolePartyPlugin plugin;
    private World overworld;
    private World nether;

    GameWorlds(RolePartyPlugin plugin) {
        this.plugin = plugin;
    }

    public World overworld() { return overworld; }
    public World nether() { return nether; }
    public boolean exists() { return overworld != null; }

    public boolean isGameWorld(World world) {
        return world != null && (world.equals(overworld) || world.equals(nether));
    }

    private String prefix() {
        return plugin.getConfig().getString("game-world-prefix", "roleparty_game");
    }

    /** 새 야생 월드 생성 (메인 스레드, 수 초 걸림). 실패하면 false */
    public boolean create() {
        if (exists()) destroy(null, false);
        String name = prefix() + "_" + (System.currentTimeMillis() / 1000);
        long seed = ThreadLocalRandom.current().nextLong();
        long started = System.currentTimeMillis();
        try {
            overworld = new WorldCreator(name).environment(World.Environment.NORMAL).seed(seed).createWorld();
            nether = new WorldCreator(name + "_nether").environment(World.Environment.NETHER).seed(seed).createWorld();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "게임 월드 생성 실패", ex);
        }
        if (overworld == null || nether == null) {
            destroy(null, false);
            return false;
        }
        overworld.setAutoSave(false);
        nether.setAutoSave(false);
        plugin.getLogger().info("게임 월드 생성: " + overworld.getName() + " (+ nether), seed=" + seed
                + ", " + (System.currentTimeMillis() - started) + "ms, 폴더=" + overworld.getWorldFolder());
        return true;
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
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> deleteWithRetry(folders));
        } else {
            deleteWithRetry(folders);
        }
    }

    /** 플러그인 시작 시: 이전에 지우지 못한 게임 월드 폴더 정리 */
    public void cleanupLeftovers() {
        // Paper 26 은 추가 월드를 <기본월드>/dimensions/<namespace>/<이름> 에 저장한다. 예전 방식(서버 폴더 바로 아래)도 함께 확인.
        List<File> parents = new ArrayList<>();
        parents.add(Bukkit.getWorldContainer());
        File dimensions = new File(Bukkit.getWorlds().getFirst().getWorldFolder(), "dimensions");
        File[] namespaces = dimensions.listFiles(File::isDirectory);
        if (namespaces != null) parents.addAll(List.of(namespaces));

        List<Path> folders = new ArrayList<>();
        for (File parent : parents) {
            File[] dirs = parent.listFiles(f -> f.isDirectory() && f.getName().startsWith(prefix() + "_"));
            if (dirs == null) continue;
            for (File dir : dirs) {
                if (Bukkit.getWorld(dir.getName()) == null) folders.add(dir.toPath());
            }
        }
        if (!folders.isEmpty()) deleteWithRetry(folders);
    }

    private void deleteWithRetry(List<Path> folders) {
        for (Path folder : folders) {
            // 안전장치: 게임 월드 이름 규칙에 맞는 폴더만 지운다 (대기실·본 월드 보호)
            Path fileName = folder.getFileName();
            if (fileName == null || !fileName.toString().startsWith(prefix() + "_")) {
                plugin.getLogger().warning("게임 월드 폴더가 아니어서 삭제하지 않음: " + folder);
                continue;
            }
            boolean deleted = false;
            for (int attempt = 1; attempt <= 5 && !deleted; attempt++) {
                try {
                    deleteRecursively(folder);
                    deleted = true;
                } catch (IOException ex) {
                    try {
                        Thread.sleep(1000L * attempt);  // 파일 잠금이 풀릴 때까지 대기
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            plugin.getLogger().info((deleted ? "게임 월드 삭제 완료: " : "게임 월드 삭제 실패 (다음 시작 때 재시도): ") + folder);
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> paths = walk.sorted(Comparator.reverseOrder()).toList();
            for (Path p : paths) Files.deleteIfExists(p);
        }
    }
}
