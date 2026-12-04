package com.agentlab.investigator.workspace;

import static org.junit.jupiter.api.Assertions.*;

import com.agentlab.investigator.agent.enums.InvestigationStatusEnum;
import com.agentlab.investigator.agent.state.InvestigationState;
import org.junit.jupiter.api.Test;

class InvestigationStateTest {

    @Test
    void shouldFollowValidInvestigationLifecycle() {
        InvestigationState state =
                new InvestigationState("test-001", "支付接口超时");

        assertEquals(InvestigationStatusEnum.CREATED, state.getStatus());

        state.startPlanning();
        assertEquals(InvestigationStatusEnum.PLANNING, state.getStatus());

        state.startInvestigation();
        assertEquals(InvestigationStatusEnum.INVESTIGATING, state.getStatus());

        state.startVerification();
        assertEquals(InvestigationStatusEnum.VERIFYING, state.getStatus());

        state.complete();
        assertEquals(InvestigationStatusEnum.COMPLETED, state.getStatus());
    }

    @Test
    void shouldRejectInvalidTransition() {
        InvestigationState state =
                new InvestigationState("test-002", "支付接口超时");

        assertThrows(
                IllegalStateException.class,
                state::complete
        );
    }

    @Test
    void shouldRejectTransitionAfterCompleted() {
        InvestigationState state =
                new InvestigationState("test-003", "支付接口超时");

        state.startPlanning();
        state.startInvestigation();
        state.startVerification();
        state.complete();

        assertThrows(
                IllegalStateException.class,
                state::markFailed
        );
    }

    @Test
    void shouldRecordToolCalls() {
        InvestigationState state =
                new InvestigationState("test-004", "支付接口超时");

        state.recordToolCall();
        state.recordToolCall();

        assertEquals(2, state.getToolCallCount());
    }
}

