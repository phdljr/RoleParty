package com.example.roleparty.ui.menu;

import com.example.roleparty.util.Msg;
import com.example.roleparty.util.Permissions;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 상자 모양 메뉴의 공통 뼈대.
 * 위·아래 줄은 테두리로 채우고, 하위 클래스는 {@link #draw()} 에서 {@link #button} 으로 버튼을 놓는다.
 * 클릭은 {@link MenuListener} 가 받아 버튼에 넘기고, 클릭 후에는 열려 있는 모든 메뉴를 다시 그린다.
 */
public abstract class Menu implements InventoryHolder {

    /** 버튼 클릭 처리 */
    @FunctionalInterface
    public interface ClickHandler {
        void onClick(Player player, ClickType click);
    }

    private final Inventory inventory;
    private final Map<Integer, ClickHandler> handlers = new HashMap<>();

    protected Menu(int rows, String title) {
        this.inventory = Bukkit.createInventory(this, rows * 9, Msg.mm(title));
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }

    public final void open(Player player) {
        render();
        player.openInventory(inventory);
    }

    /** 현재 상태로 다시 그림 */
    public final void render() {
        handlers.clear();
        inventory.clear();
        ItemStack border = item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of(), false);
        int size = inventory.getSize();
        for (int i = 0; i < size; i++) {
            if (i < 9 || i >= size - 9) inventory.setItem(i, border);
        }
        draw();
    }

    /** 버튼 배치 */
    protected abstract void draw();

    /** 이 메뉴를 쓰는 데 필요한 권한 (null 이면 누구나). 기본은 관리자 전용 */
    protected String permission() {
        return Permissions.ADMIN;
    }

    final boolean canUse(Player player) {
        String permission = permission();
        return permission == null || player.hasPermission(permission);
    }

    protected final void button(int slot, ItemStack item, ClickHandler handler) {
        inventory.setItem(slot, item);
        if (handler != null) handlers.put(slot, handler);
    }

    /** 맨 아래 줄 슬롯 번호 (0~8) */
    protected final int bottom(int column) {
        return inventory.getSize() - 9 + column;
    }

    final void click(Player player, int slot, ClickType click) {
        ClickHandler handler = handlers.get(slot);
        if (handler != null) handler.onClick(player, click);
    }

    // ------------------------------------------------------------------ 아이템 만들기

    /** 이름·설명(MiniMessage)을 가진 아이템. 기본 기울임꼴은 없앤다 */
    /** 플레이어 머리 아이템 (스킨 표시) */
    public static ItemStack head(OfflinePlayer owner, String name, List<String> lore, boolean glint) {
        ItemStack item = item(Material.PLAYER_HEAD, name, lore, glint);
        if (owner != null) item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(owner));
        return item;
    }

    public static ItemStack item(Material material, String name, List<String> lore, boolean glint) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(text(name));
            meta.lore(lore.stream().map(Menu::text).toList());
            if (glint) meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }

    private static Component text(String miniMessage) {
        return Msg.mm(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    /** 값 텍스트에 꺾쇠가 섞여도 태그로 해석되지 않게 */
    public static String escape(String text) {
        return Msg.escape(text);
    }
}
