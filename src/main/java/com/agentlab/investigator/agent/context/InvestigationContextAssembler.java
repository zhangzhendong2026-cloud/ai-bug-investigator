package com.agentlab.investigator.agent.context;

import com.agentlab.investigator.agent.state.InvestigationState;
import org.springframework.stereotype.Component;
import java.util.List;



import com.agentlab.investigator.agent.evidence.*;
import com.agentlab.investigator.agent.hypothesis.Hypothesis;


import java.util.ArrayList;

import java.util.Objects;

@Component
public class InvestigationContextAssembler {

    // 第一版的上下文限制
    private static final int MAX_EVIDENCE_ITEMS = 8;
    private static final int MAX_CONTENT_PREVIEW_CHARS = 600;

    private final EvidenceRepository evidenceRepository;

    public InvestigationContextAssembler(
            EvidenceRepository evidenceRepository) {
        this.evidenceRepository = evidenceRepository;
    }

    public InvestigationContext assemble(InvestigationState state) {

        // 1. 组装调查步骤
        List<InvestigationContext.StepContext> steps =
                state.getSteps().stream()
                        .map(step ->
                                new InvestigationContext.StepContext(
                                        step.getStepId(),
                                        step.getDescription(),
                                        step.getStatus(),
                                        step.getResult()
                                )
                        )
                        .toList();

        // 2. 解析调查关联的证据
        List<InvestigationContext.EvidenceContext> evidence =
                new ArrayList<>();

        List<String> unavailableEvidenceIds = new ArrayList<>();

        boolean evidenceTruncated = false;

        for (String evidenceId : state.getEvidenceIds()) {

            var optional = evidenceRepository.findById(evidenceId);

            if (optional.isEmpty()) {
                unavailableEvidenceIds.add(evidenceId);
                continue;
            }

            Evidence item = optional.get();

            // 防止错误地把其他调查的证据放进当前 Context
            if (!Objects.equals(
                    item.investigationId(),
                    state.getInvestigationId())) {

                unavailableEvidenceIds.add(evidenceId);
                continue;
            }

            if (evidence.size() >= MAX_EVIDENCE_ITEMS) {
                evidenceTruncated = true;
                continue;
            }

            evidence.add(toEvidenceContext(item));
        }

        // 3. 组装根因假设
        List<InvestigationContext.HypothesisContext> hypotheses =
                state.getHypotheses().stream()
                        .map(this::toHypothesisContext)
                        .toList();

        // 4. 生成最终 Context
        return new InvestigationContext(
                state.getInvestigationId(),
                state.getUserQuestion(),
                state.getStatus(),
                state.getToolCallCount(),
                steps,
                evidence,
                unavailableEvidenceIds,
                evidenceTruncated,
                hypotheses
        );
    }

    private InvestigationContext.EvidenceContext toEvidenceContext(
            Evidence evidence) {

        return new InvestigationContext.EvidenceContext(
                evidence.evidenceId(),
                evidence.type(),
                evidence.source(),
                evidence.summary(),
                preview(evidence.content()),
                evidence.filePath(),
                evidence.startLine(),
                evidence.endLine()
        );
    }

    private InvestigationContext.HypothesisContext toHypothesisContext(
            Hypothesis hypothesis) {

        return new InvestigationContext.HypothesisContext(
                hypothesis.getHypothesisId(),
                hypothesis.getDescription(),
                hypothesis.getStatus(),
                hypothesis.getSupportingEvidenceIds(),
                hypothesis.getContradictingEvidenceIds()
        );
    }

    private String preview(String content) {
        if (content == null) {
            return "";
        }

        if (content.length() <= MAX_CONTENT_PREVIEW_CHARS) {
            return content;
        }

        return content.substring(0, MAX_CONTENT_PREVIEW_CHARS)
                + "... [truncated]";
    }
}

