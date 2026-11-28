package com.agentlab.investigator.workspace.models;

public record FileHitCount(
        String filePath,
        int totalHits,
        int returnedHits
) {
}
