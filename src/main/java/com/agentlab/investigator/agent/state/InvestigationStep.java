package com.agentlab.investigator.agent.state;

import com.agentlab.investigator.agent.enums.StepStatusEnum;

public class InvestigationStep {

    private final String stepId;

    private final String description;

    private StepStatusEnum status;

    private String result;

    public InvestigationStep(String stepId, String description) {
        this.stepId = stepId;
        this.description = description;
        this.status = StepStatusEnum.PENDING;
    }

    public String getStepId() {
        return stepId;
    }

    public String getDescription() {
        return description;
    }

    public StepStatusEnum getStatus() {
        return status;
    }

    public String getResult() {
        return result;
    }

    public void markRunning() {
        this.status = StepStatusEnum.RUNNING;
    }

    public void markCompleted(String result) {
        this.status = StepStatusEnum.COMPLETED;
        this.result = result;
    }

    public void markFailed(String result) {
        this.status = StepStatusEnum.FAILED;
        this.result = result;
    }
}
