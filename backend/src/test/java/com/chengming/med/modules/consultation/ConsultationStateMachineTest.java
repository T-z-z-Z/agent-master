package com.chengming.med.modules.consultation;

import com.chengming.med.common.error.AppException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsultationStateMachineTest {

    @Test
    void allowsDocumentedTransitions() {
        assertThat(ConsultationStateMachine.canTransition("draft", "in_progress")).isTrue();
        assertThat(ConsultationStateMachine.canTransition("in_progress", "pending")).isTrue();
        assertThat(ConsultationStateMachine.canTransition("pending", "processing")).isTrue();
        assertThat(ConsultationStateMachine.canTransition("processing", "completed")).isTrue();
        assertThat(ConsultationStateMachine.canTransition("pending", "closed")).isTrue();
    }

    @Test
    void rejectsIllegalAndTerminalTransitions() {
        assertThat(ConsultationStateMachine.canTransition("draft", "pending")).isFalse();
        assertThat(ConsultationStateMachine.canTransition("completed", "processing")).isFalse();
        assertThat(ConsultationStateMachine.canTransition("closed", "in_progress")).isFalse();
        assertThatThrownBy(() -> ConsultationStateMachine.require("completed", "processing"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("不允许");
    }
}
