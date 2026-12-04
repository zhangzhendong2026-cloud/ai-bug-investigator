package com.agentlab.investigator.agent.context;

import java.util.List;

public record InvestigationContext(
        String investigationId,
        String userQuestion,
        String currentObjective,
        List<String> completedSteps,
        List<String> relevantEvidence,
        List<String> pendingSteps
) {
}
