package com.chengming.med.support;

import com.chengming.med.common.auth.CurrentUser;
import com.chengming.med.common.auth.UserContext;

import java.util.Set;

public final class TestFixtures {

    private TestFixtures() {
    }

    public static CurrentUser patient() {
        return new CurrentUser(10, "patient@demo", "patient", "林知夏", null, null,
                Set.of("consultation.use", "knowledge.read_published", "profile.self.manage"),
                "127.0.0.1", "JUnit");
    }

    public static CurrentUser doctor() {
        return new CurrentUser(2, "doctor@demo", "doctor", "周砚", 1L, "呼吸内科",
                Set.of("consultation.process", "knowledge.read_published", "profile.self.manage"),
                "127.0.0.1", "JUnit");
    }

    public static CurrentUser doctor(long userId, long departmentId) {
        return new CurrentUser(userId, "doctor" + userId + "@demo", "doctor", "医生" + userId,
                departmentId, "科室", Set.of("consultation.process", "knowledge.read_published",
                "profile.self.manage"), "127.0.0.1", "JUnit");
    }

    public static CurrentUser admin() {
        return new CurrentUser(1, "admin@demo", "admin", "陈默", null, null,
                Set.of("admin.dashboard.view", "admin.user.manage", "admin.knowledge.manage",
                        "admin.monitor.view", "admin.settings.manage", "admin.audit.view",
                        "profile.self.manage"),
                "127.0.0.1", "JUnit");
    }

    public static void loginAs(CurrentUser user) {
        UserContext.set(user);
    }

    public static void logout() {
        UserContext.clear();
    }
}
