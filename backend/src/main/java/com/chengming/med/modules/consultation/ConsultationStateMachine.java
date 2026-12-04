package com.chengming.med.modules.consultation;

import com.chengming.med.common.error.AppException;

import java.util.Map;
import java.util.Set;

/**
 * 问诊单状态机。所有状态变更必须经过此处，禁止业务代码直接拼接状态流转。
 */
public final class ConsultationStateMachine {

    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "draft", Set.of("in_progress", "closed"),
            "in_progress", Set.of("pending", "closed"),
            "pending", Set.of("processing", "closed"),
            "processing", Set.of("completed", "pending"),
            "completed", Set.of(),
            "closed", Set.of()
    );

    private ConsultationStateMachine() {
    }

    public static boolean canTransition(String from, String to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static void require(String from, String to) {
        if (!canTransition(from, to)) {
            throw AppException.conflict("当前问诊状态不允许该操作：" + label(from) + " → " + label(to));
        }
    }

    public static String label(String status) {
        return switch (status) {
            case "draft" -> "草稿";
            case "in_progress" -> "进行中";
            case "pending" -> "待处理";
            case "processing" -> "处理中";
            case "completed" -> "已完成";
            case "closed" -> "已关闭";
            default -> status;
        };
    }
}
