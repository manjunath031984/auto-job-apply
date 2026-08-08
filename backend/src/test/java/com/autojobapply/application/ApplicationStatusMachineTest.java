package com.autojobapply.application;

import com.autojobapply.application.domain.ApplicationStatusMachine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStatusMachineTest {

    @Test
    void allowsValidTransitionsAndRejectsInvalidOnes() {
        assertThat(ApplicationStatusMachine.canTransition("SAVED", "READY_TO_APPLY")).isTrue();
        assertThat(ApplicationStatusMachine.canTransition("READY_TO_APPLY", "USER_REVIEW")).isTrue();
        assertThat(ApplicationStatusMachine.canTransition("USER_REVIEW", "SUBMITTED")).isTrue();
        assertThat(ApplicationStatusMachine.canTransition("SAVED", "SUBMITTED")).isFalse();
        assertThat(ApplicationStatusMachine.canTransition("REJECTED", "OFFER")).isFalse();
        assertThat(ApplicationStatusMachine.requiresExplicitSubmit("USER_REVIEW", "SUBMITTED")).isTrue();
    }
}
