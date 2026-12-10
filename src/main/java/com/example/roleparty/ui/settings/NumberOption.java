package com.example.roleparty.ui.settings;

import com.example.roleparty.config.SettingStore;
import org.bukkit.Material;

import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;

/** 숫자 설정: 좌클릭 +, 우클릭 -, Shift 는 큰 단위. 범위 밖으로는 안 나감 */
public final class NumberOption extends SettingOption {

    private final DoubleSupplier current;
    private final double min;
    private final double max;
    private final double step;
    private final double bigStep;
    private final boolean integer;
    private final DoubleFunction<String> format;

    private NumberOption(Builder b) {
        super(b.store, b.key, b.icon, b.name, b.description);
        this.current = b.current;
        this.min = b.min;
        this.max = b.max;
        this.step = b.step;
        this.bigStep = b.bigStep;
        this.integer = b.integer;
        this.format = b.format;
    }

    public double value() {
        return current.getAsDouble();
    }

    @Override
    public String valueText() {
        return format.apply(value());
    }

    @Override
    public List<String> controls() {
        return List.of(
                "<green>좌클릭</green> <gray>+" + plain(step) + "  <green>Shift+좌클릭</green> <gray>+" + plain(bigStep),
                "<red>우클릭</red> <gray>-" + plain(step) + "  <red>Shift+우클릭</red> <gray>-" + plain(bigStep),
                "<dark_gray>범위 " + format.apply(min) + " ~ " + format.apply(max));
    }

    @Override
    protected void apply(Click click) {
        double delta = switch (click) {
            case LEFT -> step;
            case RIGHT -> -step;
            case SHIFT_LEFT -> bigStep;
            case SHIFT_RIGHT -> -bigStep;
            case DROP -> 0;
        };
        double next = Math.clamp(Math.round((value() + delta) * 100) / 100.0, min, max);
        store.set(key(), integer ? (Object) (int) Math.round(next) : (Object) next);
    }

    private String plain(double v) {
        return integer || v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    // ------------------------------------------------------------------ 빌더

    public static Builder builder(SettingStore store, String key, Material icon, String name) {
        return new Builder(store, key, icon, name);
    }

    public static final class Builder {
        private final SettingStore store;
        private final String key;
        private final Material icon;
        private final String name;
        private List<String> description = List.of();
        private DoubleSupplier current;
        private double min;
        private double max = Double.MAX_VALUE;
        private double step = 1;
        private double bigStep = 10;
        private boolean integer = true;
        private DoubleFunction<String> format = v -> String.valueOf((long) v);

        private Builder(SettingStore store, String key, Material icon, String name) {
            this.store = store;
            this.key = key;
            this.icon = icon;
            this.name = name;
        }

        public Builder description(String... lines) { this.description = List.of(lines); return this; }
        public Builder current(DoubleSupplier current) { this.current = current; return this; }
        public Builder range(double min, double max) { this.min = min; this.max = max; return this; }
        public Builder steps(double step, double bigStep) { this.step = step; this.bigStep = bigStep; return this; }
        /** 소수 값으로 저장 (기본은 정수) */
        public Builder decimal() { this.integer = false; return this; }
        public Builder format(DoubleFunction<String> format) { this.format = format; return this; }

        public NumberOption build() {
            if (current == null) throw new IllegalStateException("current 가 필요합니다: " + key);
            return new NumberOption(this);
        }
    }
}
