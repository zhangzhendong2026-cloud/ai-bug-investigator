package com.agentlab.investigator.agent.state;

import com.agentlab.investigator.agent.enums.InvestigationStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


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

    public InvestigationState(String investigationId, String userQuestion) {
        this.investigationId = Objects.requireNonNull(investigationId);
        this.userQuestion = Objects.requireNonNull(userQuestion);

        this.status = InvestigationStatus.CREATED;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    // ---------- 状态迁移 ----------

    public void startPlanning() {
        transitionTo(InvestigationStatus.PLANNING);
    }

    public void startInvestigation() {
        transitionTo(InvestigationStatus.INVESTIGATING);
    }

    public void startVerification() {
        transitionTo(InvestigationStatus.VERIFYING);
    }

    public void complete() {
        transitionTo(InvestigationStatus.COMPLETED);
    }

    public void markIncomplete() {
        transitionTo(InvestigationStatus.INCOMPLETE);
    }

    public void markFailed() {
        transitionTo(InvestigationStatus.FAILED);
    }

    private void transitionTo(InvestigationStatus target) {
        boolean allowed = switch (status) {
            case CREATED -> target == InvestigationStatus.PLANNING
                    || target == InvestigationStatus.FAILED;

            case PLANNING -> target == InvestigationStatus.INVESTIGATING
                    || target == InvestigationStatus.FAILED;

            case INVESTIGATING -> target == InvestigationStatus.VERIFYING
                    || target == InvestigationStatus.INCOMPLETE
                    || target == InvestigationStatus.FAILED;

            case VERIFYING -> target == InvestigationStatus.COMPLETED
                    || target == InvestigationStatus.INCOMPLETE
                    || target == InvestigationStatus.FAILED;

            case COMPLETED, INCOMPLETE, FAILED -> false;
        };

        if (!allowed) {
            throw new IllegalStateException(
                    "Invalid investigation transition: "
                            + status + " -> " + target
            );
        }

        this.status = target;
        touch();
    }

    // ---------- 步骤管理 ----------

    public void addStep(InvestigationStep step) {
        steps.add(Objects.requireNonNull(step));
        touch();
    }

    public void recordToolCall() {
        toolCallCount++;
        touch();
    }

    // ---------- 证据和假设 ----------

    public void addEvidenceId(String evidenceId) {
        if (evidenceId != null && !evidenceId.isBlank()) {
            evidenceIds.add(evidenceId);
            touch();
        }
    }

    public void addHypothesis(String hypothesis) {
        if (hypothesis != null && !hypothesis.isBlank()) {
            hypotheses.add(hypothesis);
            touch();
        }
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }

    // ---------- Getter ----------

    public String getInvestigationId() {
        return investigationId;
    }

    public String getUserQuestion() {
        return userQuestion;
    }

    public InvestigationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<InvestigationStep> getSteps() {
        return List.copyOf(steps);
    }

    public List<String> getEvidenceIds() {
        return List.copyOf(evidenceIds);
    }

    public List<String> getHypotheses() {
        return List.copyOf(hypotheses);
    }

    public int getToolCallCount() {
        return toolCallCount;
    }
}
