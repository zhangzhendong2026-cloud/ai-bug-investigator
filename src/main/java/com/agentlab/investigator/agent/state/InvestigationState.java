package com.agentlab.investigator.agent.state;

import com.agentlab.investigator.agent.enums.InvestigationStatus;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
public class InvestigationState {
    private final String investigationId;

    private final String userQuestion;

    private InvestigationStatus status;

    private final Instant createdAt;

    private Instant updatedAt;

    private final List<InvestigationStep> steps = new ArrayList<>();

    private final List<String> evidenceIds = new ArrayList<>();

    private final List<String> hypotheses = new ArrayList<>();

    private int toolCallCount;
    public InvestigationState(String investigationId,
                              String userQuestion) {
        this.investigationId = investigationId;
        this.userQuestion = userQuestion;
        this.status = InvestigationStatus.CREATED;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.toolCallCount = 0;
    }

}
