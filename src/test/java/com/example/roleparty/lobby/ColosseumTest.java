package com.example.roleparty.lobby;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 콜로세움 설계도 검사 (서버 없이 blockAt 만 사용) */
class ColosseumTest {

    private static boolean walkable(Material m) {
        return m != Material.AIR && m != Material.LANTERN;
    }

    /** (x,z) 기둥에서 밟을 수 있는 가장 높은 블럭 y */
    private static int topY(int x, int z) {
        for (int y = Colosseum.MAX_Y; y >= Colosseum.MIN_Y; y--) {
            if (walkable(Colosseum.blockAt(x, y, z))) return y;
        }
        return Integer.MIN_VALUE;
    }

    @Test
    @DisplayName("중앙 스폰: 바닥은 금 블럭, 머리 위 2칸은 비어 있음")
    void spawnIsClear() {
        assertEquals(Material.GOLD_BLOCK, Colosseum.blockAt(0, Colosseum.FLOOR_Y, 0));
        assertEquals(Material.AIR, Colosseum.blockAt(0, Colosseum.FLOOR_Y + 1, 0));
        assertEquals(Material.AIR, Colosseum.blockAt(0, Colosseum.FLOOR_Y + 2, 0));
    }

    @Test
    @DisplayName("바깥 벽에 빈틈 없음 (모든 방향, 바닥~꼭대기)")
    void outerWallHasNoGaps() {
        for (int deg = 0; deg < 360; deg++) {
            double a = Math.toRadians(deg + 0.5);
            int x = (int) Math.round(Math.cos(a) * 34.5);
            int z = (int) Math.round(Math.sin(a) * 34.5);
            for (int y = Colosseum.FLOOR_Y; y <= Colosseum.WALL_TOP; y++) {
                assertNotEquals(Material.AIR, Colosseum.blockAt(x, y, z),
                        "벽 구멍: (" + x + "," + y + "," + z + ")");
            }
        }
    }

    @Test
    @DisplayName("바깥 벽은 관중석 맨 위보다 충분히 높음 (뛰어넘기 불가)")
    void outerWallIsTall() {
        int topTier = Colosseum.RIM_TOP + Colosseum.TIERS - 1;
        assertTrue(Colosseum.WALL_TOP - topTier >= 3);
    }

    @Test
    @DisplayName("경기장 벽은 바닥에서 3칸 (계단 없이는 못 올라감)")
    void arenaWallHeight() {
        assertEquals(Colosseum.FLOOR_Y + 3, topY(24, 6));
        assertEquals(Colosseum.FLOOR_Y, topY(10, 5));
    }

    @Test
    @DisplayName("동서남북 계단: 한 칸씩 올라가고 머리 위 2칸 비어 있음")
    void gatesAreClimbable() {
        int[][] dirs = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
        for (int[] d : dirs) {
            int prev = topY(d[0] * 19, d[1] * 19);
            for (int along = 20; along <= 27; along++) {
                int x = d[0] * along, z = d[1] * along;
                int top = topY(x, z);
                assertTrue(top - prev <= 1, "계단이 너무 높음: (" + x + "," + z + ") " + prev + "→" + top);
                assertEquals(Material.AIR, Colosseum.blockAt(x, top + 1, z));
                assertEquals(Material.AIR, Colosseum.blockAt(x, top + 2, z));
                prev = top;
            }
        }
    }

    @Test
    @DisplayName("관중석: 한 단씩 올라가고 8단")
    void standsStepByOne() {
        // 관중석 안의 모든 블럭: 앞뒤좌우 이웃과 높이 차가 1 이하 (걸어서 오르내릴 수 있음)
        for (int x = -34; x <= 34; x++) {
            for (int z = -34; z <= 34; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r < Colosseum.RIM_OUTER || r >= Colosseum.STAND_OUTER) continue;
                int top = topY(x, z);
                int[][] nb = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
                for (int[] n : nb) {
                    double rn = Math.sqrt(n[0] * n[0] + n[1] * n[1]);
                    if (rn < Colosseum.RIM_OUTER || rn >= Colosseum.STAND_OUTER) continue;
                    assertTrue(Math.abs(topY(n[0], n[1]) - top) <= 1,
                            "관중석 단 차이 > 1: (" + x + "," + z + ") ↔ (" + n[0] + "," + n[1] + ")");
                }
            }
        }
        assertEquals(Colosseum.RIM_TOP + Colosseum.TIERS - 1, topY(23, 23));   // r ≈ 32.5 → 맨 윗단
    }

    @Test
    @DisplayName("역할 3색 문양이 바닥에 있음")
    void roleColorsOnFloor() {
        assertEquals(Material.RED_CONCRETE, Colosseum.blockAt(5, Colosseum.FLOOR_Y, 2));      // 약 22°
        assertEquals(Material.LIME_CONCRETE, Colosseum.blockAt(-5, Colosseum.FLOOR_Y, 2));    // 약 158°
        assertEquals(Material.LIGHT_BLUE_CONCRETE, Colosseum.blockAt(2, Colosseum.FLOOR_Y, -5)); // 약 292°
    }

    @Test
    @DisplayName("범위 밖은 비어 있음 (공허)")
    void outsideIsVoid() {
        assertEquals(Material.AIR, Colosseum.blockAt(36, Colosseum.FLOOR_Y, 0));
        assertEquals(Material.AIR, Colosseum.blockAt(30, Colosseum.FLOOR_Y, 30));
    }
}
