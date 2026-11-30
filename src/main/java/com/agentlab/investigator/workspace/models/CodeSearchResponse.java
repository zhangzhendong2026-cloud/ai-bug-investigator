package com.agentlab.investigator.workspace.models;


import java.util.List;

public record CodeSearchResponse(
        List<CodeSearchResult> results,
        int page,
        int pageSize,
        int totalMatches,
        int totalPages,
        boolean hasNext,
        int scannedFiles,
        int skippedFiles,
        List<String> failedFiles,
        boolean scanTruncated,
        int discoveredFiles,
        SearchCompleteness completeness,
        int matchedFiles,
        List<FileHitCount> fileHits,
        List<DirectoryFileCount> directories
) {
    public CodeSearchResponse {
        results = List.copyOf(results);
        failedFiles = List.copyOf(failedFiles);
        fileHits = List.copyOf(fileHits);
        directories = List.copyOf(directories);
    }
}
