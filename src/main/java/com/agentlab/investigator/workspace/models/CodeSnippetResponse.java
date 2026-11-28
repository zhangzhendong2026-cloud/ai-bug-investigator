package com.agentlab.investigator.workspace.models;


import java.util.List;

public record CodeSnippetResponse(
        String filePath,
        int startLine,
        int endLine,
        int totalLines,
        List<CodeLine> lines,
        boolean hasMoreBefore,
        boolean hasMoreAfter
) {
    public CodeSnippetResponse {
        lines = List.copyOf(lines);
    }
}
