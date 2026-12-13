package com.example.roleparty.game;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 파티 목표. 게임마다 켜진 목표 중 1개를 뽑아 모든 파티에 똑같이 부여한다.
 * playerCheck 가 있는 목표는 GameManager 가 매초 (게임 월드에 있는) 파티원 상태로 판정하고,
 * 없는 목표는 GoalListener 가 이벤트로 판정한다.
 */
public enum Goal {
    // ----- 기본 10개
    DIAMOND("다이아몬드 얻기", "파티원 누구든 인벤토리에 다이아몬드 1개",
            Tier.NORMAL, Material.DIAMOND, has(Material.DIAMOND)),
    IRON_GOLEM("철골렘 만들기", "파티원이 철 블럭 + 호박으로 철골렘 소환",
            Tier.NORMAL, Material.CARVED_PUMPKIN, null),
    ENTER_NETHER("네더 입장", "네더 포탈을 만들어 파티원 1명이 네더에 들어가기",
            Tier.NORMAL, Material.OBSIDIAN, null),
    VILLAGER_TRADE("주민과 거래", "파티원이 주민(또는 떠돌이 상인)과 거래 1회",
            Tier.NORMAL, Material.EMERALD, null),
    BLAZE_ROD("블레이즈 막대 얻기", "파티원 누구든 인벤토리에 블레이즈 막대 1개 (몬스터 필요)",
            Tier.HARD, Material.BLAZE_ROD, has(Material.BLAZE_ROD)),
    CAKE("케이크 만들기", "파티원 누구든 인벤토리에 케이크 1개 (밀·우유·달걀·설탕)",
            Tier.NORMAL, Material.CAKE, has(Material.CAKE)),
    ENDER_PEARL("엔더진주 얻기", "파티원 누구든 인벤토리에 엔더진주 1개 (몬스터 필요)",
            Tier.HARD, Material.ENDER_PEARL, has(Material.ENDER_PEARL)),
    TAME_WOLF("늑대 길들이기", "파티원이 뼈로 늑대 1마리 길들이기",
            Tier.NORMAL, Material.BONE, null),
    IRON_ARMOR("철 갑옷 한 벌 입기", "파티원 1명이 철 투구·흉갑·각반·부츠를 모두 착용",
            Tier.NORMAL, Material.IRON_CHESTPLATE, Goal::wearsFullIron),
    ENCHANT("마법부여 하기", "파티원이 마법부여대로 아이템 1개 마법부여",
            Tier.HARD, Material.ENCHANTING_TABLE, null),

    // ----- 아이템 만들기·얻기
    GOLDEN_APPLE("황금 사과 만들기", "파티원 누구든 인벤토리에 황금 사과 1개 (금 주괴 8 + 사과)",
            Tier.NORMAL, Material.GOLDEN_APPLE, has(Material.GOLDEN_APPLE)),
    DIAMOND_PICKAXE("다이아 곡괭이 만들기", "파티원 누구든 인벤토리에 다이아몬드 곡괭이 1개",
            Tier.HARD, Material.DIAMOND_PICKAXE, has(Material.DIAMOND_PICKAXE)),
    EMERALD("에메랄드 얻기", "파티원 누구든 인벤토리에 에메랄드 1개 (산 채굴 또는 주민 거래)",
            Tier.NORMAL, Material.EMERALD_ORE, has(Material.EMERALD)),
    COMPASS("나침반 만들기", "파티원 누구든 인벤토리에 나침반 1개 (철 주괴 4 + 레드스톤)",
            Tier.EASY, Material.COMPASS, has(Material.COMPASS)),
    SPYGLASS("망원경 만들기", "파티원 누구든 인벤토리에 망원경 1개 (구리 주괴 2 + 자수정 조각)",
            Tier.HARD, Material.SPYGLASS, has(Material.SPYGLASS)),
    HONEY_BOTTLE("꿀병 얻기", "파티원 누구든 인벤토리에 꿀병 1개 (벌집 + 유리병)",
            Tier.NORMAL, Material.HONEY_BOTTLE, has(Material.HONEY_BOTTLE)),
    PUMPKIN_PIE("호박 파이 만들기", "파티원 누구든 인벤토리에 호박 파이 1개 (호박·설탕·달걀)",
            Tier.EASY, Material.PUMPKIN_PIE, has(Material.PUMPKIN_PIE)),
    BOOKSHELF("책장 만들기", "파티원 누구든 인벤토리에 책장 1개 (책 3 = 종이 + 가죽)",
            Tier.NORMAL, Material.BOOKSHELF, has(Material.BOOKSHELF)),
    SHIELD("방패 들기", "파티원 1명이 왼손(보조 손)에 방패 들기",
            Tier.EASY, Material.SHIELD, Goal::holdsShieldOffhand),

    // ----- 모으기·수치
    WOOL_COLORS("양털 5색 모으기", "파티원 1명의 인벤토리에 서로 다른 색 양털 5종류",
            Tier.NORMAL, Material.PINK_WOOL, distinct(m -> m.name().endsWith("_WOOL"), 5)),
    COOKED_FOODS("요리 3종류 모으기", "파티원 1명의 인벤토리에 서로 다른 구운 음식 3종류",
            Tier.EASY, Material.COOKED_BEEF, distinct(Goal::isCookedFood, 3)),
    LOG_STACK("원목 64개 모으기", "파티원 1명의 인벤토리에 원목(종류 무관) 합계 64개",
            Tier.EASY, Material.OAK_LOG, total(m -> m.name().endsWith("_LOG") || m.name().endsWith("_STEM"), 64)),
    LEVEL_15("경험치 15레벨", "파티원 1명이 경험치 15레벨 달성 (채굴·제련·번식·낚시)",
            Tier.HARD, Material.EXPERIENCE_BOTTLE, p -> p.getLevel() >= 15),

    // ----- 이동
    SKY_HIGH("하늘 높이 오르기", "파티원 1명이 야생 오버월드에서 높이 Y 200 이상 도달",
            Tier.NORMAL, Material.SCAFFOLDING, inOverworld(p -> p.getLocation().getY() >= 200)),
    DEEP_DOWN("깊이 파고들기", "파티원 1명이 야생 오버월드에서 높이 Y -40 아래로 내려가기",
            Tier.NORMAL, Material.DEEPSLATE, inOverworld(p -> p.getLocation().getY() <= -40)),

    // ----- 행동 (이벤트 판정)
    SNOW_GOLEM("눈골렘 만들기", "파티원이 눈 블럭 2개 + 호박으로 눈골렘 소환",
            Tier.EASY, Material.SNOW_BLOCK, null),
    TAME_HORSE("말 길들이기", "파티원이 말·당나귀·노새·라마 중 1마리 길들이기",
            Tier.NORMAL, Material.SADDLE, null),
    TAME_CAT("고양이 길들이기", "파티원이 날생선으로 고양이 1마리 길들이기 (마을 근처)",
            Tier.NORMAL, Material.COD, null),
    BREED_ANIMALS("동물 번식시키기", "파티원이 동물 2마리에게 먹이를 줘 새끼 1마리 탄생",
            Tier.EASY, Material.WHEAT, null),
    CATCH_FISH("물고기 낚기", "파티원이 낚싯대로 물고기(보물·쓰레기 포함) 1번 낚기",
            Tier.EASY, Material.FISHING_ROD, null);

    /** 난이도 (메뉴·안내 표시용) */
    public enum Tier {
        EASY("쉬움", "green"), NORMAL("보통", "yellow"), HARD("어려움", "red");

        private final String label;
        private final String color;

        Tier(String label, String color) {
            this.label = label;
            this.color = color;
        }

        public String label() { return label; }

        /** MiniMessage 형식, 예: <green>쉬움</green> */
        public String mini() { return "<" + color + ">" + label + "</" + color + ">"; }
    }

    private final String displayName;
    private final String description;
    private final Tier tier;
    private final Material icon;
    /** 파티원 한 명의 상태로 판정하는 목표의 조건 (이벤트로 판정하면 null) */
    private final Predicate<Player> playerCheck;

    Goal(String displayName, String description, Tier tier, Material icon, Predicate<Player> playerCheck) {
        this.displayName = displayName;
        this.description = description;
        this.tier = tier;
        this.icon = icon;
        this.playerCheck = playerCheck;
    }

    public String displayName() { return displayName; }
    public String description() { return description; }
    public Tier tier() { return tier; }
    public Material icon() { return icon; }

    /** 매초 상태로 판정하는 목표인지 */
    public boolean checkedByState() { return playerCheck != null; }

    /** 이 파티원이 목표를 달성한 상태인지 (이벤트 판정 목표는 항상 false) */
    public boolean achievedBy(Player player) {
        return playerCheck != null && playerCheck.test(player);
    }

    // ------------------------------------------------------------------ 판정 조건 만들기

    private static Predicate<Player> has(Material material) {
        return p -> p.getInventory().contains(material);
    }

    /** 조건에 맞는 아이템이 서로 다른 종류로 n가지 이상 */
    private static Predicate<Player> distinct(Predicate<Material> filter, int n) {
        return p -> {
            Set<Material> kinds = EnumSet.noneOf(Material.class);
            for (ItemStack item : p.getInventory().getContents()) {
                if (item != null && filter.test(item.getType())) kinds.add(item.getType());
            }
            return kinds.size() >= n;
        };
    }

    /** 조건에 맞는 아이템 개수 합계가 n개 이상 */
    private static Predicate<Player> total(Predicate<Material> filter, int n) {
        return p -> Arrays.stream(p.getInventory().getContents())
                .filter(item -> item != null && filter.test(item.getType()))
                .mapToInt(ItemStack::getAmount).sum() >= n;
    }

    /** 오버월드(네더·엔드 제외)에 있을 때만 판정 */
    private static Predicate<Player> inOverworld(Predicate<Player> check) {
        return p -> p.getWorld().getEnvironment() == World.Environment.NORMAL && check.test(p);
    }

    private static final Set<Material> COOKED = EnumSet.of(
            Material.COOKED_BEEF, Material.COOKED_PORKCHOP, Material.COOKED_CHICKEN, Material.COOKED_MUTTON,
            Material.COOKED_RABBIT, Material.COOKED_COD, Material.COOKED_SALMON, Material.BAKED_POTATO,
            Material.DRIED_KELP);

    static boolean isCookedFood(Material material) {
        return COOKED.contains(material);
    }

    private static boolean holdsShieldOffhand(Player p) {
        return is(p.getInventory().getItemInOffHand(), Material.SHIELD);
    }

    private static boolean wearsFullIron(Player p) {
        PlayerInventory inv = p.getInventory();
        return is(inv.getHelmet(), Material.IRON_HELMET)
                && is(inv.getChestplate(), Material.IRON_CHESTPLATE)
                && is(inv.getLeggings(), Material.IRON_LEGGINGS)
                && is(inv.getBoots(), Material.IRON_BOOTS);
    }

    private static boolean is(ItemStack item, Material material) {
        return item != null && item.getType() == material;
    }
}
