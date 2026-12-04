package com.agentlab.investigator.agent.state;

import com.agentlab.investigator.agent.enums.StepStatus;

public class InvestigationStep {

    private final String stepId;

    private final String description;

    private StepStatus status;

    private String result;

    public InvestigationStep(String stepId, String description) {
        this.stepId = stepId;
        this.description = description;
        this.status = StepStatus.PENDING;
    }

    public String getStepId() {
        return stepId;
    }

    public String getDescription() {
        return description;
    }

    public StepStatus getStatus() {
        return status;
    }

    public String getResult() {
        return result;
    }

    public void markRunning() {
        this.status = StepStatus.RUNNING;
    }

    public void markCompleted(String result) {
        this.status = StepStatus.COMPLETED;
        this.result = result;
    }

    public void markFailed(String result) {
        this.status = StepStatus.FAILED;
        this.result = result;
    }
}
