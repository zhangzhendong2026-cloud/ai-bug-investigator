package com.agentlab.investigator.agent.hypothesis;

import com.agentlab.investigator.agent.enums.HypothesisStatusEnum;

import java.util.LinkedHashSet;
import java.util.Set;

public class Hypothesis {

    private final String hypothesisId;
    private final String description;

    private HypothesisStatusEnum status;

    //支持的证据
    private final Set<String> supportingEvidenceIds =
            new LinkedHashSet<>();
    //反对的证据
    private final Set<String> contradictingEvidenceIds =
            new LinkedHashSet<>();

    public Hypothesis(String hypothesisId, String description) {
        this.hypothesisId = hypothesisId;
        this.description = description;
        this.status = HypothesisStatusEnum.PROPOSED;
    }

    public void startInvestigation() {
        if (status != HypothesisStatusEnum.PROPOSED) {
            throw new IllegalStateException(
                    "Only proposed hypothesis can start investigation"
            );
        }
        status = HypothesisStatusEnum.INVESTIGATING;
    }

    public void addSupportingEvidence(String evidenceId) {
        supportingEvidenceIds.add(evidenceId);
    }

    public void addContradictingEvidence(String evidenceId) {
        contradictingEvidenceIds.add(evidenceId);
    }

    public void markSupported() {
        status = HypothesisStatusEnum.SUPPORTED;
    }

    public void markRejected() {
        status = HypothesisStatusEnum.REJECTED;
    }

    public void markInconclusive() {
        status = HypothesisStatusEnum.INCONCLUSIVE;
    }

    public String getHypothesisId() {
        return hypothesisId;
    }

    public String getDescription() {
        return description;
    }

    public HypothesisStatusEnum getStatus() {
        return status;
    }

    public Set<String> getSupportingEvidenceIds() {
        return Set.copyOf(supportingEvidenceIds);
    }

    public Set<String> getContradictingEvidenceIds() {
        return Set.copyOf(contradictingEvidenceIds);
    }
}
