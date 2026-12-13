package com.example.roleparty.ui.settings;

import com.example.roleparty.config.Settings;
import com.example.roleparty.game.GameManager;
import com.example.roleparty.game.GameState;
import com.example.roleparty.game.Goal;
import com.example.roleparty.game.GoalPool;
import com.example.roleparty.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.Plugin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.example.roleparty.config.Settings.*;

/**
 * 관리자용 GUI (/game settings, /game goals).
 * 설정 항목 정의와 클릭 결과 처리(저장·알림·로그)를 맡고, 화면은 {@link SettingsMenu} / {@link GoalsMenu} 가 그린다.
 * 바뀐 값은 config.yml 에 바로 저장되고, 누가 무엇을 바꿨는지 서버 로그에 남는다.
 */
public final class SettingsGui {

    private final Plugin plugin;
    private final Settings settings;
    private final GameManager game;
    /** 슬롯 → 항목 (설정 메뉴 화면 배치) */
    private final Map<Integer, SettingOption> layout;

    public SettingsGui(Plugin plugin, Settings settings, GameManager game) {
        this.plugin = plugin;
        this.settings = settings;
        this.game = game;
        this.layout = Collections.unmodifiableMap(buildLayout(settings));
    }

    public void openSettings(Player player) {
        new SettingsMenu(this).open(player);
    }

    public void openGoals(Player player) {
        new GoalsMenu(this, game.goals()).open(player);
    }

    // 클릭 처리 중에 다른 창을 바로 열면 안 되므로 다음 틱에 연다
    void openSettingsLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> openSettings(player));
    }

    void openGoalsLater(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> openGoals(player));
    }

    Map<Integer, SettingOption> layout() {
        return layout;
    }

    // ------------------------------------------------------------------ 설정 항목 배치

    private static Map<Integer, SettingOption> buildLayout(Settings s) {
        Map<Integer, SettingOption> m = new LinkedHashMap<>();

        // 2번째 줄: 파티 · 역할 교대 · 대기실
        m.put(10, NumberOption.builder(s, PARTY_SIZE, Material.PLAYER_HEAD, "파티 최대 인원")
                .current(s::partySize).range(1, 9).steps(1, 1).format(v -> (long) v + "명")
                .description("<gray>이미 만든 파티 인원은 줄어들지 않음").build());
        m.put(11, new ToggleOption(s, REQUIRE_FULL_PARTY, Material.OAK_DOOR, "인원 다 채워야 시작", s::requireFullParty,
                "<gray>끄면 인원이 모자라도 시작 (혼자 테스트용)"));
        m.put(12, NumberOption.builder(s, ROTATION_SECONDS, Material.CLOCK, "역할 교대 주기")
                .current(s::rotationSeconds).range(10, 1800).steps(10, 60).format(v -> Msg.time((int) v))
                .description("<gray>게임 중에 바꾸면 다음 교대부터 적용").build());
        m.put(13, NumberOption.builder(s, ROTATION_WARNING_SECONDS, Material.BELL, "교대 미리 알림")
                .current(s::rotationWarningSeconds).range(0, 60).steps(1, 5).format(v -> (long) v + "초 전")
                .description("<gray>0이면 알리지 않음").build());
        m.put(14, new ChoiceOption(s, ROLES_EXTRA_MEMBERS, Material.ARMOR_STAND, "3명 넘을 때 역할",
                choices("SHARE", "역할 나눠 맡기", "SUPPORT", "남는 사람은 지원"), () -> s.extraMembersMode().name(),
                "<gray>나눠 맡기: 모두 역할 1개, 같은 역할을 여럿이 (4명 2·1·1)",
                "<gray>지원: 3명만 역할, 나머지는 조합·상자 같은 공용 행동만",
                "<gray>어느 쪽이든 교대하며 모든 자리를 돌아감"));
        m.put(15, new ChoiceOption(s, LOBBY_GAMEMODE, Material.GRASS_BLOCK, "대기실 게임모드",
                choices("ADVENTURE", "모험", "SURVIVAL", "생존"), () -> s.lobbyGameMode().name(),
                "<gray>관리자 권한이 없는 사람에게 적용", "<gray>다음에 대기실로 올 때부터 적용"));

        // 3번째 줄: 페널티 · 시작/종료
        m.put(16, new ToggleOption(s, PLAYER_START_ENABLED, Material.LEVER, "플레이어가 게임 시작",
                s::playerStartEnabled,
                "<gray>켜면 파티장이 /party ready (파티 메뉴의 준비 버튼)",
                "<gray>모든 파티가 준비되면 관리자 없이 자동 시작", "<gray>끄면 관리자만 /game start"));
        m.put(30, NumberOption.builder(s, PLAYER_START_MIN_PARTIES, Material.WHITE_BANNER, "플레이어 시작 최소 파티 수")
                .current(s::playerStartMinParties).range(1, 10).steps(1, 1).format(v -> (long) v + "파티")
                .description("<gray>파티가 이보다 적으면 모두 준비해도 시작하지 않음").build());
        m.put(17, new ToggleOption(s, LOBBY_PVP, Material.IRON_SWORD, "대기실 PvP", s::lobbyPvp,
                "<gray>켜면 대기실에서 플레이어끼리 공격 가능 (화살 포함)",
                "<gray>낙하·공허 등 다른 피해는 계속 없음",
                "<gray>죽어도 아이템을 잃지 않고 대기실에서 부활",
                "<gray>게임 월드의 PvP 는 이 설정과 관계없이 금지"));
        m.put(19, NumberOption.builder(s, PENALTY_DAMAGE, Material.REDSTONE, "페널티 피해")
                .current(s::penaltyDamage).range(0, 20).steps(1, 2).decimal().format(SettingsGui::hearts)
                .description("<gray>역할 밖 행동 1번당 깎이는 체력").build());
        m.put(20, NumberOption.builder(s, PENALTY_MIN_HEALTH, Material.GOLDEN_APPLE, "페널티 최소 체력")
                .current(s::penaltyMinHealth).range(1, 20).steps(1, 2).decimal().format(SettingsGui::hearts)
                .description("<gray>이 아래로는 깎지 않음", "<gray>'페널티로 사망'이 켜져 있으면 무시").build());
        m.put(21, NumberOption.builder(s, PENALTY_COOLDOWN_MS, Material.REPEATER, "페널티 간격")
                .current(s::penaltyCooldownMs).range(0, 10000).steps(100, 1000).format(v -> v / 1000 + "초")
                .description("<gray>이 시간 안의 위반은 한 번만 깎음").build());
        m.put(22, new ToggleOption(s, PENALTY_CAN_KILL, Material.SKELETON_SKULL, "페널티로 사망", s::penaltyCanKill,
                "<gray>켜면 페널티로 체력이 0이 되어 죽을 수 있음", "<gray>끄면 최소 체력 아래로는 깎지 않음"));
        m.put(23, NumberOption.builder(s, COUNTDOWN_SECONDS, Material.FIREWORK_ROCKET, "시작 카운트다운")
                .current(s::countdownSeconds).range(1, 30).steps(1, 5).format(v -> (long) v + "초").build());
        m.put(24, NumberOption.builder(s, SPAWN_DISTANCE, Material.COMPASS, "파티 간 거리")
                .current(s::spawnDistance).range(0, 5000).steps(50, 250).format(v -> (long) v + "블럭")
                .description("<gray>야생 월드 스폰에서 각 파티 시작 지점까지").build());
        m.put(25, NumberOption.builder(s, RETURN_DELAY_SECONDS, Material.ENDER_PEARL, "우승 후 귀환 대기")
                .current(s::returnDelaySeconds).range(0, 120).steps(1, 10).format(v -> (long) v + "초").build());

        // 4번째 줄: 시작 시 처리
        m.put(28, new ToggleOption(s, RESET_PLAYERS_ON_START, Material.CHEST, "시작 시 인벤토리 초기화",
                s::resetPlayersOnStart, "<gray>인벤토리·엔더상자·체력·효과 초기화"));
        m.put(29, new ToggleOption(s, SET_DAY_ON_START, Material.SUNFLOWER, "시작 시 아침으로",
                s::setDayOnStart, "<gray>날씨도 맑음으로"));
        m.put(31, new ToggleOption(s, PENALTY_WHOLE_PARTY, Material.TNT, "파티 전체 페널티", s::penaltyWholeParty,
                "<gray>켜면 한 명이 위반해도 파티원 전체가 피해", "<gray>끄면 위반한 사람만 피해"));
        m.put(32, new ToggleOption(s, DISCONNECT_REASSIGN, Material.LEAD, "나간 사람 역할 재배정",
                s::reassignRolesOnDisconnect,
                "<gray>켜면 게임 중 나간 파티원의 역할을 남은 사람이 나눠 맡음", "<gray>돌아오면 다시 원래대로 나눔"));
        m.put(33, NumberOption.builder(s, DISCONNECT_FORFEIT_SECONDS, Material.WITHER_SKELETON_SKULL, "전원 이탈 시 탈락")
                .current(s::forfeitSeconds).range(0, 1800).steps(30, 300)
                .format(v -> v == 0 ? "탈락 없음" : Msg.time((int) v) + " 후")
                .description("<gray>파티원이 모두 이 시간 넘게 접속하지 않으면 탈락", "<gray>다른 파티가 모두 탈락하면 남은 파티 우승").build());
        m.put(34, new ToggleOption(s, SHOW_ROLES_TO_ALL, Material.NAME_TAG, "역할을 모두에게 표시",
                s::showRolesToAll,
                "<gray>켜면 이름표·탭 목록의 역할이 다른 파티에게도 보임", "<gray>끄면 같은 파티원에게만"));
        return m;
    }

    private static Map<String, String> choices(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return map;
    }

    /** 체력 수치 → 하트 표시 (2.0 = 하트 1칸) */
    static String hearts(double health) {
        double h = health / 2;
        return "하트 " + (h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h)) + "칸";
    }

    List<String> settingsInfo() {
        return List.of(
                "<gray>게임 상태: <white>" + game.state().name(),
                "<gray>켜진 목표: <white>" + game.goals().enabled().size() + "/" + Goal.values().length,
                "",
                "<gray>항목을 클릭하면 바로 바뀌고 저장됩니다.",
                "<gray>숫자: 좌클릭 +, 우클릭 -, Shift 는 크게",
                "<gray>Q 키: 그 항목을 기본값으로");
    }

    // ------------------------------------------------------------------ 클릭 결과

    void change(Player player, SettingOption option, ClickType type) {
        SettingOption.Click click = toClick(type);
        if (click == null) return;
        String before = option.valueText();
        if (option.click(click)) {
            changed(player, option.name(), option.key(), before, option.valueText());
        } else {
            refused(player);
        }
    }

    void goalClicked(Player player, Goal goal, ClickType type) {
        if (type == ClickType.SHIFT_LEFT) {
            if (game.state() != GameState.LOBBY) {
                Msg.send(player, "<red>이미 게임이 진행 중입니다.");
                refused(player);
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                game.start(player, goal);
            });
            return;
        }
        if (type != ClickType.LEFT && type != ClickType.RIGHT) return;

        GoalPool pool = game.goals();
        String before = pool.isEnabled(goal) ? "켜짐" : "꺼짐";
        if (pool.toggle(goal)) {
            changed(player, "목표 " + goal.displayName(), GOALS_DISABLED, before, pool.isEnabled(goal) ? "켜짐" : "꺼짐");
        } else {
            player.sendActionBar(Msg.mm("<red>목표는 최소 1개는 켜져 있어야 합니다."));
            refused(player);
        }
    }

    void reload(Player player) {
        settings.reload();
        Msg.send(player, "<green>config.yml 을 다시 불러왔습니다.");
    }

    private void changed(Player player, String name, String key, String before, String after) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
        player.sendActionBar(Msg.mm("<yellow><name></yellow> <gray><before> → <white><after>",
                Msg.p("name", name), Msg.p("before", before), Msg.p("after", after)));
        plugin.getLogger().info("[설정] " + player.getName() + ": " + key + " (" + name + ") " + before + " -> " + after);
    }

    private static void refused(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f);
    }

    private static SettingOption.Click toClick(ClickType type) {
        return switch (type) {
            case LEFT -> SettingOption.Click.LEFT;
            case RIGHT -> SettingOption.Click.RIGHT;
            case SHIFT_LEFT -> SettingOption.Click.SHIFT_LEFT;
            case SHIFT_RIGHT -> SettingOption.Click.SHIFT_RIGHT;
            case DROP, CONTROL_DROP -> SettingOption.Click.DROP;
            default -> null;
        };
    }
}
