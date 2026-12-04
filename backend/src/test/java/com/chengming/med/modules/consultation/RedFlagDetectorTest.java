package com.chengming.med.modules.consultation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RedFlagDetectorTest {

    private final RedFlagDetector detector = new RedFlagDetector();

    @Test
    void detectsEmergencyKeywords() {
        assertThat(detector.containsRedFlag("突然胸痛，喘不上气")).isTrue();
        assertThat(detector.matches("突然胸痛，喘不上气")).contains("胸痛", "喘不上气");
        assertThat(detector.containsRedFlag("意识不清，抽搐")).isTrue();
    }

    @Test
    void detectsVeryHighTemperature() {
        assertThat(detector.containsRedFlag("孩子发热到 39.8 度")).isTrue();
        assertThat(detector.containsRedFlag("体温 38.2 度")).isFalse();
    }

    @Test
    void normalSymptomsAreNotFlagged() {
        assertThat(detector.containsRedFlag("咳嗽三天，有轻微咽痛")).isFalse();
        assertThat(detector.containsRedFlag("")).isFalse();
        assertThat(detector.containsRedFlag(null)).isFalse();
    }
}
