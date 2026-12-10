package com.example.roleparty.game;

/** 게임 진행 단계 */
public enum GameState {
    /** 대기 (파티 편성 가능) */
    LOBBY,
    /** 야생 월드 생성 · 카운트다운 */
    COUNTDOWN,
    /** 진행 중 (역할 제한 적용) */
    RUNNING,
    /** 우승 후 대기실 귀환 대기 (역할 제한 없음) */
    ENDING;

    /** 파티원이 게임 월드에 있는 단계인지 */
    public boolean inProgress() {
        return this == RUNNING || this == ENDING;
    }
}
