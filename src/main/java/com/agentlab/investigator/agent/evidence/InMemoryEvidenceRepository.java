package com.agentlab.investigator.agent.evidence;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryEvidenceRepository implements EvidenceRepository {

    private final ConcurrentMap<String, Evidence> evidenceStore =
            new ConcurrentHashMap<>();

    @Override
    public void save(Evidence evidence) {
        Evidence previous = evidenceStore.putIfAbsent(
                evidence.evidenceId(), evidence
        );

        if (previous != null) {
            throw new IllegalStateException(
                    "Evidence already exists: " + evidence.evidenceId()
            );
        }
    }

    @Override
    public Optional<Evidence> findById(String evidenceId) {
        return Optional.ofNullable(evidenceStore.get(evidenceId));
    }

    @Override
    public List<Evidence> findByInvestigationId(String investigationId) {
        return evidenceStore.values().stream()
                .filter(e -> e.investigationId().equals(investigationId))
                .toList();
    }
}
