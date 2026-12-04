package com.agentlab.investigator.agent.evidence;

import com.agentlab.investigator.agent.enums.EvidenceTypeEnum;

import java.time.Instant;
import java.util.Objects;

public record Evidence(
        String evidenceId,
        String investigationId,
        EvidenceTypeEnum type,
        String source,
        String content,
        String summary,
        String filePath,
        Integer startLine,
        Integer endLine,
        Instant createdAt
) {
    public Evidence {
        Objects.requireNonNull(evidenceId);
        Objects.requireNonNull(investigationId);
        Objects.requireNonNull(type);
        Objects.requireNonNull(source);
        Objects.requireNonNull(content);
        Objects.requireNonNull(createdAt);
    }
}
