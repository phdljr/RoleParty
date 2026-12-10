package com.example.roleparty.ui.settings;

import com.example.roleparty.config.SettingStore;
import org.bukkit.Material;

import java.util.List;

/**
 * 설정 메뉴의 항목 하나 (설정 키 1개).
 * 클릭 종류에 따라 값을 바꿔 저장하고, Q(버리기) 키는 공통으로 기본값 복원.
 * 화면(아이템) 그리기는 {@link SettingsMenu} 가 맡는다.
 */
public abstract class SettingOption {

    /** 메뉴에서 받은 클릭 (Bukkit ClickType 을 단순화) */
    public enum Click { LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT, DROP }

    private final String key;
    private final Material icon;
    private final String name;
    private final List<String> description;
    protected final SettingStore store;

    protected SettingOption(SettingStore store, String key, Material icon, String name, List<String> description) {
        this.store = store;
        this.key = key;
        this.icon = icon;
        this.name = name;
        this.description = description;
    }

    public String key() { return key; }
    public Material icon() { return icon; }
    public String name() { return name; }
    /** 설명 줄 (MiniMessage) */
    public List<String> description() { return description; }

    /** 현재 값 (일반 텍스트) */
    public abstract String valueText();

    /** 조작법 안내 줄 (MiniMessage) */
    public abstract List<String> controls();

    /** 켜진 상태 등 강조 표시 여부 */
    public boolean highlighted() { return false; }

    /** 클릭 처리. @return 값이 바뀌었으면 true */
    public final boolean click(Click click) {
        String before = valueText();
        if (click == Click.DROP) {
            Object def = store.defaultValue(key);
            if (def == null) return false;
            store.set(key, def);
        } else {
            apply(click);
        }
        return !before.equals(valueText());
    }

    /** DROP 외 클릭 처리 */
    protected abstract void apply(Click click);
}
