package com.example.roleparty.lobby;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * 대기실 콜로세움 설계도. (0, 0) 을 중심으로 한 원형 건물.
 *
 * <pre>
 *  반지름   0 ~ 23.5  경기장 바닥 (y=64) - 중앙 금 문양, 역할 3색(빨강·초록·하늘) 원, 바다 랜턴 링
 *          23.5~25.5  경기장 벽 (y=64~67) - 안쪽 면에 역할 3색 띠, 30°마다 랜턴
 *          25.5~33.5  관중석 8단 (y=67~74) - 홀수 단은 역할 3색 테라코타
 *          33.5~35.5  바깥 벽 (y=64~82) - 아치 창문, 석영 기둥, 꼭대기 랜턴
 *  동서남북 4곳에 경기장 ↔ 관중석 계단, 바닥 아래는 그릇 모양 받침.
 * </pre>
 * 블럭 결정은 {@link #blockAt} 순수 함수라 서버 없이 테스트할 수 있다.
 */
public final class Colosseum {

    /** 설계를 바꾸면 올릴 것 - 서버 시작 시 자동으로 다시 짓는다 */
    public static final int VERSION = 1;

    public static final int FLOOR_Y = 64;
    public static final double ARENA_R = 23.5;
    public static final double RIM_OUTER = 25.5;
    public static final int TIERS = 8;
    public static final double STAND_OUTER = RIM_OUTER + TIERS;   // 33.5
    public static final double WALL_OUTER = STAND_OUTER + 2;      // 35.5
    public static final int RIM_TOP = FLOOR_Y + 3;                // 67
    public static final int WALL_TOP = 82;

    static final int BOUND = 37;
    static final int MIN_Y = FLOOR_Y - 6;   // 58
    static final int MAX_Y = WALL_TOP + 4;  // 86

    private Colosseum() {}

    /** 월드에 짓는다 (범위 안 나머지는 공기로 비움). @return 놓은 블럭 수(공기 제외) */
    public static int build(World world) {
        int placed = 0;
        for (int x = -BOUND; x <= BOUND; x++) {
            for (int z = -BOUND; z <= BOUND; z++) {
                for (int y = MIN_Y; y <= MAX_Y; y++) {
                    Material m = blockAt(x, y, z);
                    Block b = world.getBlockAt(x, y, z);
                    if (b.getType() != m) b.setType(m, false);
                    if (m != Material.AIR) placed++;
                }
            }
        }
        return placed;
    }

    /** (x, y, z) 에 놓일 블럭 */
    public static Material blockAt(int x, int y, int z) {
        double r = Math.sqrt((double) x * x + (double) z * z);
        double angle = Math.toDegrees(Math.atan2(z, x));
        if (angle < 0) angle += 360;

        if (r >= WALL_OUTER) return Material.AIR;

        // ---- 바닥 아래 그릇 모양 받침
        if (y < FLOOR_Y - 1) {
            int depth = (FLOOR_Y - 1) - y;               // 1..5
            return r < WALL_OUTER - depth * 4 ? (depth % 2 == 0 ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE)
                    : Material.AIR;
        }
        if (y == FLOOR_Y - 1) return Material.STONE_BRICKS;

        // ---- 동서남북 계단 (경기장 → 관중석 첫 단)
        int gate = gateStep(x, z);
        if (gate >= 0) {
            int top = Math.min(FLOOR_Y + gate, RIM_TOP);
            if (y < top) return Material.STONE_BRICKS;
            if (y == top) return Material.POLISHED_ANDESITE;
            if (r < RIM_OUTER) return Material.AIR;   // 벽·관중석 쪽은 아래 규칙대로 계속
        }

        // ---- 경기장 바닥
        if (r < ARENA_R) {
            return y == FLOOR_Y ? floor(x, z, r, angle) : Material.AIR;
        }

        // ---- 경기장 벽
        if (r < RIM_OUTER) {
            if (y < RIM_TOP) {
                boolean innerFace = r < ARENA_R + 1;
                if (innerFace && (y == FLOOR_Y + 1 || y == FLOOR_Y + 2) && !nearAngle(r, angle, 30, 1.0)) {
                    return sectorWool(angle);
                }
                return Material.STONE_BRICKS;
            }
            if (y == RIM_TOP) return nearAngle(r, angle, 30, 0.8) ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS;
            if (y == RIM_TOP + 1 && r < ARENA_R + 1 && nearAngle(r, angle, 30, 0.6)) return Material.LANTERN;
            return Material.AIR;
        }

        // ---- 관중석
        if (r < STAND_OUTER) {
            int tier = (int) (r - RIM_OUTER);           // 0..7
            int top = RIM_TOP + tier;                   // 67..74
            if (y < top) return Material.STONE_BRICKS;
            if (y == top) {
                if (aisle(x, z)) return Material.POLISHED_ANDESITE;
                return tier % 2 == 1 ? sectorTerracotta(angle) : Material.SMOOTH_SANDSTONE;
            }
            return Material.AIR;
        }

        // ---- 바깥 벽 (33.5 ~ 35.5)
        if (y > WALL_TOP + 1) return Material.AIR;
        if (y == WALL_TOP + 1) {
            return r < STAND_OUTER + 1 && nearAngle(r, angle, 30, 0.6) ? Material.LANTERN : Material.AIR;
        }
        if (y == WALL_TOP) return Material.CHISELED_STONE_BRICKS;
        if (y == WALL_TOP - 2 || y == FLOOR_Y + 11) return Material.POLISHED_ANDESITE;   // 띠 장식 (80, 75)

        double arc = arcFromNearest(r, angle, 10);        // 10°마다 아치
        boolean upperWindow = y >= FLOOR_Y + 12 && y <= WALL_TOP - 3;   // 76..79
        boolean lowerWindow = y >= FLOOR_Y + 3 && y <= FLOOR_Y + 8;     // 67..72 (바깥에서 보임)
        double half = segmentArc(r, 10) / 2;
        if ((upperWindow || lowerWindow) && Math.abs(arc - half) < 1.6) {
            return Material.LIGHT_GRAY_STAINED_GLASS;
        }
        if (upperWindow && arc < 0.8 && r < STAND_OUTER + 1) return Material.QUARTZ_PILLAR;
        return Material.STONE_BRICKS;
    }

    // ------------------------------------------------------------------ 바닥 무늬

    private static Material floor(int x, int z, double r, double angle) {
        if (r < 1.5) return Material.GOLD_BLOCK;
        if (r < 3.5) return Material.QUARTZ_BLOCK;
        if (r < 7.5) return sectorConcrete(angle);
        if (r < 8.5) return Material.SMOOTH_QUARTZ;
        if (r >= 18.5 && r < 19.5) {
            return nearAngle(r, angle, 30, 0.75) ? Material.SEA_LANTERN : Material.CUT_SANDSTONE;
        }
        return (((x >> 1) + (z >> 1)) & 1) == 0 ? Material.SMOOTH_SANDSTONE : Material.CUT_SANDSTONE;
    }

    // ------------------------------------------------------------------ 역할 3색 (0~120 파괴, 120~240 설치, 240~360 엔티티)

    private static int sector(double angle) {
        return (int) (angle / 120) % 3;
    }

    private static Material sectorConcrete(double angle) {
        return switch (sector(angle)) {
            case 0 -> Material.RED_CONCRETE;
            case 1 -> Material.LIME_CONCRETE;
            default -> Material.LIGHT_BLUE_CONCRETE;
        };
    }

    private static Material sectorWool(double angle) {
        return switch (sector(angle)) {
            case 0 -> Material.RED_WOOL;
            case 1 -> Material.LIME_WOOL;
            default -> Material.LIGHT_BLUE_WOOL;
        };
    }

    private static Material sectorTerracotta(double angle) {
        return switch (sector(angle)) {
            case 0 -> Material.RED_TERRACOTTA;
            case 1 -> Material.LIME_TERRACOTTA;
            default -> Material.LIGHT_BLUE_TERRACOTTA;
        };
    }

    // ------------------------------------------------------------------ 기하 헬퍼

    /** 가장 가까운 step° 배수 방향까지의 호 길이(블럭) */
    static double arcFromNearest(double r, double angle, double step) {
        double off = angle % step;
        double d = Math.min(off, step - off);
        return Math.toRadians(d) * r;
    }

    static double segmentArc(double r, double step) {
        return Math.toRadians(step) * r;
    }

    static boolean nearAngle(double r, double angle, double step, double maxArc) {
        return arcFromNearest(r, angle, step) < maxArc;
    }

    /** 동서남북 계단 위치면 경기장 바닥에서 몇 칸째인지(1..), 아니면 -1 */
    static int gateStep(int x, int z) {
        int along;
        int across;
        if (Math.abs(x) <= 1 && Math.abs(z) >= 20 && Math.abs(z) <= 25) {
            along = Math.abs(z);
            across = x;
        } else if (Math.abs(z) <= 1 && Math.abs(x) >= 20 && Math.abs(x) <= 25) {
            along = Math.abs(x);
            across = z;
        } else {
            return -1;
        }
        return Math.abs(across) <= 1 ? along - 20 : -1;   // 20 → 0(바닥), 21 → 1, 22 → 2, 23+ → 3(테두리 높이)
    }

    /** 관중석 통로 (동서남북 일직선) */
    static boolean aisle(int x, int z) {
        return Math.abs(x) <= 1 || Math.abs(z) <= 1;
    }
}
