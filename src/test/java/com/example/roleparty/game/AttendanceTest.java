package com.example.roleparty.game;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 접속 끊김·탈락 판정 테스트 (서버 없이 실행) */
class AttendanceTest {

    @Test
    @DisplayName("전원 부재가 탈락 시간에 닿으면 탈락, 한 번만 ELIMINATED")
    void eliminatedAfterForfeit() {
        Attendance a = new Attendance();
        a.reset(2);
        for (int i = 1; i < 5; i++) assertEquals(Attendance.Status.ABSENT, a.tick(1, false, 5));
        assertEquals(4, a.absentSeconds(1));
        assertEquals(Attendance.Status.ELIMINATED, a.tick(1, false, 5));
        assertTrue(a.isEliminated(1));
        assertEquals(Attendance.Status.ABSENT, a.tick(1, true, 5), "탈락 후 돌아와도 복귀하지 않음");
        assertTrue(a.isEliminated(1));
    }

    @Test
    @DisplayName("한 명이라도 돌아오면 부재 시간 초기화")
    void returnResetsTimer() {
        Attendance a = new Attendance();
        a.reset(2);
        a.tick(1, false, 5);
        a.tick(1, false, 5);
        assertEquals(Attendance.Status.PRESENT, a.tick(1, true, 5));
        assertEquals(0, a.absentSeconds(1));
        for (int i = 0; i < 4; i++) a.tick(1, false, 5);
        assertFalse(a.isEliminated(1));
    }

    @Test
    @DisplayName("탈락 시간 0 이면 탈락하지 않음")
    void zeroMeansNever() {
        Attendance a = new Attendance();
        a.reset(1);
        for (int i = 0; i < 1000; i++) assertEquals(Attendance.Status.ABSENT, a.tick(1, false, 0));
        assertFalse(a.isEliminated(1));
    }

    @Test
    @DisplayName("게임 합류 기록과 초기화")
    void joinedAndReset() {
        Attendance a = new Attendance();
        a.reset(3);
        UUID id = UUID.randomUUID();
        assertFalse(a.hasJoined(id));
        a.markJoined(id);
        assertTrue(a.hasJoined(id));
        assertEquals(3, a.startingParties());
        a.tick(7, false, 1);
        a.reset(2);
        assertFalse(a.hasJoined(id));
        assertFalse(a.isEliminated(7));
    }
}
