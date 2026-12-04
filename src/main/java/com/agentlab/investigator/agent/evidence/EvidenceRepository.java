package com.agentlab.investigator.agent.evidence;


import java.util.List;
import java.util.Optional;

public interface EvidenceRepository {

    void save(Evidence evidence);

    Optional<Evidence> findById(String evidenceId);

    List<Evidence> findByInvestigationId(String investigationId);
}
