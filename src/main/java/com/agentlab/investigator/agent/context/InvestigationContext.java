package com.agentlab.investigator.agent.context;

import java.util.List;



import com.agentlab.investigator.agent.enums.*;

import java.util.Set;

public record InvestigationContext(
        String investigationId,
        String userQuestion,
        InvestigationStatusEnum status,
        int toolCallCount,
        List<StepContext> steps,
        List<EvidenceContext> relevantEvidence,
        List<String> unavailableEvidenceIds,
        boolean evidenceTruncated,
        List<HypothesisContext> hypotheses
) {

    public InvestigationContext {
        steps = List.copyOf(steps);
        relevantEvidence = List.copyOf(relevantEvidence);
        unavailableEvidenceIds = List.copyOf(unavailableEvidenceIds);
        hypotheses = List.copyOf(hypotheses);
    }

    public record StepContext(
            String stepId,
            String description,
            StepStatusEnum status,
            String result
    ) {}

    public record EvidenceContext(
            String evidenceId,
            EvidenceTypeEnum type,
            String source,
            String summary,
            String contentPreview,
            String filePath,
            Integer startLine,
            Integer endLine
    ) {}

    public record HypothesisContext(
            String hypothesisId,
            String description,
            HypothesisStatusEnum status,
            Set<String> supportingEvidenceIds,
            Set<String> contradictingEvidenceIds
    ) {
        public HypothesisContext {
            supportingEvidenceIds = Set.copyOf(supportingEvidenceIds);
            contradictingEvidenceIds = Set.copyOf(contradictingEvidenceIds);
        }
    }
}

