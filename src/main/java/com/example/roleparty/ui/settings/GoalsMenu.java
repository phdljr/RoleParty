package com.example.roleparty.ui.settings;

import com.example.roleparty.game.Goal;
import com.example.roleparty.game.GoalPool;
import com.example.roleparty.ui.menu.Menu;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 목표 관리 메뉴: 무작위 후보 켜기/끄기, 골라서 바로 시작 */
final class GoalsMenu extends Menu {

    /** 목표를 놓는 첫 슬롯 (2번째 줄부터 4줄 = 36칸) */
    private static final int FIRST_SLOT = 9;
    private static final int MAX_GOALS = 36;

    private final SettingsGui gui;
    private final GoalPool pool;

    GoalsMenu(SettingsGui gui, GoalPool pool) {
        super(6, "<dark_gray>역할파티 목표 관리");
        this.gui = gui;
        this.pool = pool;
    }

    @Override
    protected void draw() {
        Goal[] goals = Goal.values();
        int enabled = pool.enabled().size();
        button(4, item(Material.TARGET, "<gold><bold>목표 관리", List.of(
                "<gray>켜진 목표 <white>" + enabled + "/" + goals.length + "</white>개 중 무작위로 1개를 뽑습니다.",
                "<gray>반짝이는 목표가 켜진 목표입니다.",
                "<gray>난이도: " + Goal.Tier.EASY.mini() + " <gray>·</gray> " + Goal.Tier.NORMAL.mini()
                        + " <gray>·</gray> " + Goal.Tier.HARD.mini(),
                "",
                "<yellow>클릭</yellow> <gray>켜기/끄기 (마지막 1개는 끌 수 없음)",
                "<gold>Shift+좌클릭</gold> <gray>이 목표로 바로 게임 시작"), false), null);

        for (int i = 0; i < goals.length && i < MAX_GOALS; i++) {
            Goal goal = goals[i];
            button(FIRST_SLOT + i, render(goal), (player, click) -> gui.goalClicked(player, goal, click));
        }

        button(bottom(0), item(Material.ARROW, "<yellow>설정으로 돌아가기", List.of(), false),
                (player, click) -> gui.openSettingsLater(player));
        button(bottom(4), item(Material.BARRIER, "<red>닫기", List.of(), false), (player, click) -> player.closeInventory());
    }

    private ItemStack render(Goal goal) {
        boolean on = pool.isEnabled(goal);
        List<String> lore = new ArrayList<>();
        lore.add(on ? "<green>● 무작위 후보에 포함" : "<dark_gray>○ 제외됨");
        lore.add("<gray>난이도 " + goal.tier().mini());
        lore.add("");
        lore.add("<gray>" + escape(goal.description()));
        lore.add("<dark_gray>판정: " + (goal.checkedByState() ? "인벤토리·상태를 매초 확인" : "행동하는 순간"));
        lore.add("<dark_gray>/game start " + goal.name().toLowerCase(Locale.ROOT));
        return item(goal.icon(), (on ? "<yellow>" : "<gray>") + goal.displayName(), lore, on);
    }
}
