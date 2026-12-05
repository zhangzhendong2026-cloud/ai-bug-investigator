package com.agentlab.investigator.agent.state;

import com.agentlab.investigator.agent.enums.InvestigationStatusEnum;
import com.agentlab.investigator.agent.hypothesis.Hypothesis;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;


public class InvestigationState {

    private final String investigationId;
    private final String userQuestion;

    private InvestigationStatusEnum status;

    private final Instant createdAt;
    private Instant updatedAt;

    private final List<InvestigationStep> steps = new ArrayList<>();
    private final List<String> evidenceIds = new ArrayList<>();
    private final List<Hypothesis> hypotheses = new ArrayList<Hypothesis>();

    private int toolCallCount;

    public InvestigationState(String investigationId, String userQuestion) {
        this.investigationId = Objects.requireNonNull(investigationId);
        this.userQuestion = Objects.requireNonNull(userQuestion);

        this.status = InvestigationStatusEnum.CREATED;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    // ---------- 状态迁移 ----------

    public void startPlanning() {
        transitionTo(InvestigationStatusEnum.PLANNING);
    }

    public void startInvestigation() {
        transitionTo(InvestigationStatusEnum.INVESTIGATING);
    }

    public void startVerification() {
        transitionTo(InvestigationStatusEnum.VERIFYING);
    }

    public void complete() {
        transitionTo(InvestigationStatusEnum.COMPLETED);
    }

    public void markIncomplete() {
        transitionTo(InvestigationStatusEnum.INCOMPLETE);
    }

    public void markFailed() {
        transitionTo(InvestigationStatusEnum.FAILED);
    }

    private void transitionTo(InvestigationStatusEnum target) {
        boolean allowed = switch (status) {
            case CREATED -> target == InvestigationStatusEnum.PLANNING
                    || target == InvestigationStatusEnum.FAILED;

            case PLANNING -> target == InvestigationStatusEnum.INVESTIGATING
                    || target == InvestigationStatusEnum.FAILED;

            case INVESTIGATING -> target == InvestigationStatusEnum.VERIFYING
                    || target == InvestigationStatusEnum.INCOMPLETE
                    || target == InvestigationStatusEnum.FAILED;

            case VERIFYING -> target == InvestigationStatusEnum.COMPLETED
                    || target == InvestigationStatusEnum.INCOMPLETE
                    || target == InvestigationStatusEnum.FAILED;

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
        if (evidenceId != null && !evidenceId.isBlank()
                && !evidenceIds.contains(evidenceId)) {
            evidenceIds.add(evidenceId);
            touch();
        }
    }

    public void addHypothesis(Hypothesis hypothesis) {
        Objects.requireNonNull(hypothesis);
        hypotheses.add(hypothesis);
        touch();
    }

    public Optional<Hypothesis> findHypothesis(String hypothesisId) {
        return hypotheses.stream()
                .filter(h -> h.getHypothesisId().equals(hypothesisId))
                .findFirst();
    }
    public List<Hypothesis> getHypotheses() {
        return List.copyOf(hypotheses);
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

    public InvestigationStatusEnum getStatus() {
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


    public int getToolCallCount() {
        return toolCallCount;
    }
}
