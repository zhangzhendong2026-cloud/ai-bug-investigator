package com.agentlab.investigator.workspace.models;

import java.util.List;

public record WorkspaceFileScanResult(
        List<String> files,
        int maxFiles,
        boolean truncated
) {
    public WorkspaceFileScanResult {
        files = List.copyOf(files);
    }
}
