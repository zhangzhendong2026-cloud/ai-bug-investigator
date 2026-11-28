package com.agentlab.investigator.workspace.models;


public record CodeSearchResult(
        String filePath,
        int lineNumber,
        String lineContent,
        int indent,
        MatchType matchType
) {
}
