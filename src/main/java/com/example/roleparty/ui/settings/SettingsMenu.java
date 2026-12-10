package com.example.roleparty.ui.settings;

import com.example.roleparty.util.Msg;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 설정 메뉴 화면 하나 (6줄 상자). 열 때마다 새로 만들고, 값이 바뀌면 다시 그린다. */
final class SettingsMenu implements InventoryHolder {

    static final int SIZE = 54;
    static final int INFO_SLOT = 4;
    static final int RELOAD_SLOT = 45;
    static final int CLOSE_SLOT = 49;

    private final Inventory inventory;
    private final Map<Integer, SettingOption> options;
    private final Supplier<List<String>> info;

    SettingsMenu(Map<Integer, SettingOption> options, Supplier<List<String>> info) {
        this.options = options;
        this.info = info;
        this.inventory = Bukkit.createInventory(this, SIZE, Msg.mm("<dark_gray>역할파티 게임 설정"));
        render();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    SettingOption optionAt(int slot) {
        return options.get(slot);
    }

    void render() {
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of(), false);
        for (int i = 0; i < SIZE; i++) {
            boolean border = i < 9 || i >= SIZE - 9;
            inventory.setItem(i, border ? filler : null);
        }
        inventory.setItem(INFO_SLOT, item(Material.NETHER_STAR, "<gold><bold>게임 설정", info.get(), false));
        inventory.setItem(RELOAD_SLOT, item(Material.BOOK, "<aqua>config.yml 다시 불러오기",
                List.of("<gray>파일을 직접 고쳤을 때 사용"), false));
        inventory.setItem(CLOSE_SLOT, item(Material.BARRIER, "<red>닫기", List.of(), false));
        options.forEach((slot, option) -> inventory.setItem(slot, render(option)));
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

    private static ItemStack item(Material material, String name, List<String> lore, boolean glint) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(plain(name));
            meta.lore(lore.stream().map(SettingsMenu::plain).toList());
            if (glint) meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }

    /** 아이템 이름·설명의 기본 기울임꼴 제거 */
    private static Component plain(String miniMessage) {
        return Msg.mm(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    /** 값 텍스트에 꺾쇠가 섞여도 태그로 해석되지 않게 */
    private static String escape(String text) {
        return text.replace("<", "\\<");
    }
}
