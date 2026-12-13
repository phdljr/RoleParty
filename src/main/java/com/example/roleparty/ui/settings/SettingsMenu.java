package com.example.roleparty.ui.settings;

import com.example.roleparty.ui.menu.Menu;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 게임 설정 메뉴 (6줄) */
final class SettingsMenu extends Menu {

    private final SettingsGui gui;

    SettingsMenu(SettingsGui gui) {
        super(6, "<dark_gray>역할파티 게임 설정");
        this.gui = gui;
    }

    @Override
    protected void draw() {
        button(4, item(Material.NETHER_STAR, "<gold><bold>게임 설정", gui.settingsInfo(), false), null);
        gui.layout().forEach((slot, option) ->
                button(slot, render(option), (player, click) -> gui.change(player, option, click)));

        button(bottom(0), item(Material.BOOK, "<aqua>config.yml 다시 불러오기",
                List.of("<gray>파일을 직접 고쳤을 때 사용"), false), (player, click) -> gui.reload(player));
        button(bottom(2), item(Material.TARGET, "<gold>목표 관리",
                List.of("<gray>무작위로 뽑을 목표 켜기/끄기", "<gray>목표를 골라 바로 시작"), false),
                (player, click) -> gui.openGoalsLater(player));
        button(bottom(4), item(Material.BARRIER, "<red>닫기", List.of(), false), (player, click) -> player.closeInventory());
    }

    private static ItemStack render(SettingOption option) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>현재: <white><bold>" + escape(option.valueText()));
        lore.add("");
        lore.addAll(option.description());
        lore.add("");
        lore.addAll(option.controls());
        lore.add("<dark_gray>Q: 기본값으로");
        return item(option.icon(), "<yellow>" + option.name(), lore, option.highlighted());
    }
}
