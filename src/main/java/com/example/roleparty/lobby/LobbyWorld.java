package com.example.roleparty.lobby;

import com.example.roleparty.world.VoidGenerator;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * 공허(void) 대기실 월드 + 콜로세움.
 * 월드가 처음 만들어지거나 콜로세움 설계 버전이 바뀌면 자동으로 (다시) 짓는다.
 */
public final class LobbyWorld {

    private static final double CENTER = 0.5;

    private final Plugin plugin;
    private final String worldName;
    private final NamespacedKey builtKey;
    private World world;

    public LobbyWorld(Plugin plugin, String worldName) {
        this.plugin = plugin;
        this.worldName = worldName;
        this.builtKey = new NamespacedKey(plugin, "colosseum_version");
    }

    public World world() { return world; }

    /** 콜로세움 중앙 (경기장 바닥 위) */
    public Location spawn() {
        return new Location(world, CENTER, Colosseum.FLOOR_Y + 1, CENTER, 0f, 0f);
    }

    /** 대기실 월드 불러오기/생성 + 콜로세움 건설. 메인 스레드, 서버 시작 시 1회 */
    public boolean load() {
        world = new WorldCreator(worldName)
                .environment(World.Environment.NORMAL)
                .type(WorldType.FLAT)
                .generateStructures(false)
                .generator(new VoidGenerator(CENTER, Colosseum.FLOOR_Y + 1, CENTER))
                .createWorld();
        if (world == null) {
            plugin.getLogger().severe("대기실 월드를 만들지 못했습니다: " + worldName);
            return false;
        }

        world.setDifficulty(Difficulty.PEACEFUL);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setTime(6000);  // 정오 고정
        world.setStorm(false);
        world.setThundering(false);
        world.setSpawnLocation(spawn());

        Integer built = world.getPersistentDataContainer().get(builtKey, PersistentDataType.INTEGER);
        if (built == null || built < Colosseum.VERSION) {
            long t = System.currentTimeMillis();
            int blocks = rebuild();
            world.save();
            plugin.getLogger().info("콜로세움 건설 완료 (v" + Colosseum.VERSION + ", 블럭 " + blocks + "개, "
                    + (System.currentTimeMillis() - t) + "ms)");
        }
        return true;
    }

    /** 콜로세움을 (다시) 짓고 버전 기록. @return 놓은 블럭 수 */
    public int rebuild() {
        int blocks = Colosseum.build(world);
        world.getPersistentDataContainer().set(builtKey, PersistentDataType.INTEGER, Colosseum.VERSION);
        return blocks;
    }

    /** 콜로세움 안쪽인지: 관중석 바깥 경계 안 + 높이 범위 */
    public boolean isInside(Location loc) {
        double x = loc.getX() - CENTER, z = loc.getZ() - CENTER;
        double max = Colosseum.STAND_OUTER;
        return x * x + z * z <= max * max
                && loc.getY() >= Colosseum.FLOOR_Y - 2 && loc.getY() <= Colosseum.WALL_TOP + 3;
    }
}
