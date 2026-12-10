package com.example.roleparty.config;

/** 설정값 쓰기 창구 (GUI 설정 항목이 사용). 테스트에서는 메모리 구현으로 바꿔 끼운다. */
public interface SettingStore {

    /** 값을 바꾸고 저장 */
    void set(String path, Object value);

    /** 기본값 (없으면 null) */
    Object defaultValue(String path);
}
