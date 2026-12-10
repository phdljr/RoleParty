package com.example.roleparty.ui.settings;

import com.example.roleparty.config.SettingStore;
import org.bukkit.Material;

import java.util.List;
import java.util.function.BooleanSupplier;

/** 켜기/끄기 설정: 클릭하면 반전 */
public final class ToggleOption extends SettingOption {

    private final BooleanSupplier current;

    public ToggleOption(SettingStore store, String key, Material icon, String name, BooleanSupplier current,
                        String... description) {
        super(store, key, icon, name, List.of(description));
        this.current = current;
    }

    public boolean value() {
        return current.getAsBoolean();
    }

    @Override
    public String valueText() {
        return value() ? "켜짐" : "꺼짐";
    }

    @Override
    public boolean highlighted() {
        return value();
    }

    @Override
    public List<String> controls() {
        return List.of("<yellow>클릭</yellow> <gray>켜기/끄기");
    }

    @Override
    protected void apply(Click click) {
        store.set(key(), !value());
    }
}
