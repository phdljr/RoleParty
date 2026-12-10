package com.example.roleparty.ui.settings;

import com.example.roleparty.config.SettingStore;
import com.example.roleparty.ui.settings.SettingOption.Click;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 설정 GUI 항목의 값 변경 규칙 테스트 (서버 없이 실행) */
class SettingOptionTest {

    /** 메모리 설정 저장소 */
    private static final class MemoryStore implements SettingStore {
        final Map<String, Object> values = new HashMap<>();
        final Map<String, Object> defaults = new HashMap<>();

        @Override public void set(String path, Object value) { values.put(path, value); }
        @Override public Object defaultValue(String path) { return defaults.get(path); }

        double number(String key) { return ((Number) values.get(key)).doubleValue(); }
    }

    private static NumberOption number(MemoryStore store, double start, boolean decimal) {
        store.values.put("n", start);
        var b = NumberOption.builder(store, "n", Material.CLOCK, "숫자")
                .current(() -> store.number("n")).range(10, 100).steps(10, 50);
        if (decimal) b.decimal();
        return b.build();
    }

    @Test
    @DisplayName("숫자: 좌클릭 +, 우클릭 -, Shift 는 큰 단위")
    void numberSteps() {
        MemoryStore store = new MemoryStore();
        NumberOption option = number(store, 30, false);
        assertTrue(option.click(Click.LEFT));
        assertEquals(40, store.number("n"));
        option.click(Click.RIGHT);
        assertEquals(30, store.number("n"));
        option.click(Click.SHIFT_LEFT);
        assertEquals(80, store.number("n"));
        option.click(Click.SHIFT_RIGHT);
        assertEquals(30, store.number("n"));
    }

    @Test
    @DisplayName("숫자: 범위를 넘지 않고, 끝에서 더 누르면 변경 없음")
    void numberClamps() {
        MemoryStore store = new MemoryStore();
        NumberOption option = number(store, 90, false);
        option.click(Click.SHIFT_LEFT);
        assertEquals(100, store.number("n"));
        assertFalse(option.click(Click.LEFT));
        option.click(Click.SHIFT_RIGHT);
        option.click(Click.SHIFT_RIGHT);
        option.click(Click.SHIFT_RIGHT);
        assertEquals(10, store.number("n"));
    }

    @Test
    @DisplayName("숫자: 정수 설정은 Integer, 소수 설정은 Double 로 저장")
    void numberStoredType() {
        MemoryStore store = new MemoryStore();
        number(store, 30, false).click(Click.LEFT);
        assertEquals(Integer.class, store.values.get("n").getClass());
        number(store, 30, true).click(Click.LEFT);
        assertEquals(Double.class, store.values.get("n").getClass());
    }

    @Test
    @DisplayName("Q 키: 기본값으로 복원")
    void dropResetsToDefault() {
        MemoryStore store = new MemoryStore();
        store.defaults.put("n", 50);
        NumberOption option = number(store, 30, false);
        assertTrue(option.click(Click.DROP));
        assertEquals(50, store.number("n"));
        assertFalse(option.click(Click.DROP));
    }

    @Test
    @DisplayName("켜기/끄기: 클릭할 때마다 반전")
    void toggleFlips() {
        MemoryStore store = new MemoryStore();
        store.values.put("t", true);
        ToggleOption option = new ToggleOption(store, "t", Material.CHEST, "토글", () -> (Boolean) store.values.get("t"));
        assertTrue(option.highlighted());
        option.click(Click.LEFT);
        assertEquals(false, store.values.get("t"));
        assertEquals("꺼짐", option.valueText());
        option.click(Click.RIGHT);
        assertEquals(true, store.values.get("t"));
    }

    @Test
    @DisplayName("선택: 좌클릭 다음, 우클릭 이전 (순환)")
    void choiceCycles() {
        MemoryStore store = new MemoryStore();
        store.values.put("c", "A");
        Map<String, String> choices = new LinkedHashMap<>();
        choices.put("A", "가");
        choices.put("B", "나");
        choices.put("C", "다");
        ChoiceOption option = new ChoiceOption(store, "c", Material.GRASS_BLOCK, "선택", choices,
                () -> (String) store.values.get("c"));
        assertEquals("가", option.valueText());
        option.click(Click.LEFT);
        assertEquals("B", store.values.get("c"));
        option.click(Click.RIGHT);
        option.click(Click.RIGHT);
        assertEquals("C", store.values.get("c"));
        option.click(Click.LEFT);
        assertEquals("A", store.values.get("c"));
    }

    @Test
    @DisplayName("체력 수치를 하트 칸으로 표시")
    void heartsFormat() {
        assertEquals("하트 1칸", SettingsGui.hearts(2.0));
        assertEquals("하트 0.5칸", SettingsGui.hearts(1.0));
    }
}
