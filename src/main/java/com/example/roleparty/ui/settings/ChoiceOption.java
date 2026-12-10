package com.example.roleparty.ui.settings;

import com.example.roleparty.config.SettingStore;
import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 여러 값 중 하나: 좌클릭 다음, 우클릭 이전 (순환). 값은 키 문자열로 저장 */
public final class ChoiceOption extends SettingOption {

    /** 저장값 → 표시 이름 (순서 유지) */
    private final Map<String, String> choices;
    private final List<String> values;
    private final Supplier<String> current;

    public ChoiceOption(SettingStore store, String key, Material icon, String name, Map<String, String> choices,
                        Supplier<String> current, String... description) {
        super(store, key, icon, name, List.of(description));
        this.choices = choices;
        this.values = List.copyOf(choices.keySet());
        this.current = current;
    }

    public String value() {
        return current.get();
    }

    @Override
    public String valueText() {
        return choices.getOrDefault(value(), value());
    }

    @Override
    public List<String> controls() {
        return List.of("<green>좌클릭</green> <gray>다음  <red>우클릭</red> <gray>이전",
                "<dark_gray>" + String.join(" / ", choices.values()));
    }

    @Override
    protected void apply(Click click) {
        int index = Math.max(0, values.indexOf(value()));
        int dir = click == Click.RIGHT || click == Click.SHIFT_RIGHT ? -1 : 1;
        store.set(key(), values.get(Math.floorMod(index + dir, values.size())));
    }
}
