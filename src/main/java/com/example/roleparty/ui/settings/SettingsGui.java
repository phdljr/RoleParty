package com.example.roleparty.ui.settings;

import com.example.roleparty.config.Settings;
import com.example.roleparty.game.GameManager;
import com.example.roleparty.util.Msg;
import com.example.roleparty.util.Permissions;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.example.roleparty.config.Settings.*;

/**
 * 관리자용 게임 설정 GUI (/game settings).
 * 클릭하면 값이 바로 바뀌고 config.yml 에 저장된다. 누가 무엇을 바꿨는지 서버 로그에 남긴다.
 */
public final class SettingsGui implements Listener {

    private final Plugin plugin;
    private final Settings settings;
    private final GameManager game;
    /** 슬롯 → 항목 (화면 배치) */
    private final Map<Integer, SettingOption> layout;

    public SettingsGui(Plugin plugin, Settings settings, GameManager game) {
        this.plugin = plugin;
        this.settings = settings;
        this.game = game;
        this.layout = buildLayout(settings);
    }

    public void open(Player player) {
        player.openInventory(new SettingsMenu(layout, this::infoLines).getInventory());
    }

    // ------------------------------------------------------------------ 항목 배치

    private static Map<Integer, SettingOption> buildLayout(Settings s) {
        Map<Integer, SettingOption> m = new LinkedHashMap<>();

        // 2번째 줄: 파티 · 역할 교대 · 대기실
        m.put(10, NumberOption.builder(s, PARTY_SIZE, Material.PLAYER_HEAD, "파티 최대 인원")
                .current(s::partySize).range(1, 6).steps(1, 1).format(v -> (long) v + "명")
                .description("<gray>이미 만든 파티 인원은 줄어들지 않음").build());
        m.put(11, new ToggleOption(s, REQUIRE_FULL_PARTY, Material.OAK_DOOR, "인원 다 채워야 시작", s::requireFullParty,
                "<gray>끄면 인원이 모자라도 시작 (혼자 테스트용)"));
        m.put(12, NumberOption.builder(s, ROTATION_SECONDS, Material.CLOCK, "역할 교대 주기")
                .current(s::rotationSeconds).range(10, 1800).steps(10, 60).format(v -> Msg.time((int) v))
                .description("<gray>게임 중에 바꾸면 다음 교대부터 적용").build());
        m.put(13, NumberOption.builder(s, ROTATION_WARNING_SECONDS, Material.BELL, "교대 미리 알림")
                .current(s::rotationWarningSeconds).range(0, 60).steps(1, 5).format(v -> (long) v + "초 전")
                .description("<gray>0이면 알리지 않음").build());
        m.put(15, new ChoiceOption(s, LOBBY_GAMEMODE, Material.GRASS_BLOCK, "대기실 게임모드",
                choices("ADVENTURE", "모험", "SURVIVAL", "생존"), () -> s.lobbyGameMode().name(),
                "<gray>관리자 권한이 없는 사람에게 적용", "<gray>다음에 대기실로 올 때부터 적용"));

        // 3번째 줄: 페널티 · 시작/종료
        m.put(19, NumberOption.builder(s, PENALTY_DAMAGE, Material.REDSTONE, "페널티 피해")
                .current(s::penaltyDamage).range(0, 20).steps(1, 2).decimal().format(SettingsGui::hearts)
                .description("<gray>역할 밖 행동 1번당 깎이는 체력").build());
        m.put(20, NumberOption.builder(s, PENALTY_MIN_HEALTH, Material.GOLDEN_APPLE, "페널티 최소 체력")
                .current(s::penaltyMinHealth).range(1, 20).steps(1, 2).decimal().format(SettingsGui::hearts)
                .description("<gray>이 아래로는 깎지 않음 (페널티로는 죽지 않음)").build());
        m.put(21, NumberOption.builder(s, PENALTY_COOLDOWN_MS, Material.REPEATER, "페널티 간격")
                .current(s::penaltyCooldownMs).range(0, 10000).steps(100, 1000).format(v -> v / 1000 + "초")
                .description("<gray>이 시간 안의 위반은 한 번만 깎음").build());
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

    private List<String> infoLines() {
        List<String> lines = new ArrayList<>();
        lines.add("<gray>게임 상태: <white>" + game.state().name());
        lines.add("");
        lines.add("<gray>항목을 클릭하면 바로 바뀌고 저장됩니다.");
        lines.add("<gray>숫자: 좌클릭 +, 우클릭 -, Shift 는 크게");
        lines.add("<gray>Q 키: 그 항목을 기본값으로");
        return lines;
    }

    // ------------------------------------------------------------------ 클릭 처리

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof SettingsMenu menu)) return;
        e.setCancelled(true);   // 메뉴가 열려 있으면 아이템 이동은 모두 막음
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!player.hasPermission(Permissions.ADMIN)) {
            player.closeInventory();
            return;
        }

        int slot = e.getRawSlot();
        if (slot == SettingsMenu.CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot == SettingsMenu.RELOAD_SLOT) {
            settings.reload();
            Msg.send(player, "<green>config.yml 을 다시 불러왔습니다.");
            refreshOpenMenus();
            return;
        }

        SettingOption option = menu.optionAt(slot);
        SettingOption.Click click = toClick(e.getClick());
        if (option == null || click == null) return;

        String before = option.valueText();
        if (option.click(click)) {
            String after = option.valueText();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
            player.sendActionBar(Msg.mm("<yellow><name></yellow> <gray><before> → <white><after>",
                    Msg.p("name", option.name()), Msg.p("before", before), Msg.p("after", after)));
            plugin.getLogger().info("[설정] " + player.getName() + ": " + option.key() + " " + before + " -> " + after);
            refreshOpenMenus();
        } else {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.8f);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof SettingsMenu) e.setCancelled(true);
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

    /** 여러 관리자가 동시에 열어 둔 메뉴도 함께 갱신 */
    private void refreshOpenMenus() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof SettingsMenu menu) menu.render();
        }
    }
}
