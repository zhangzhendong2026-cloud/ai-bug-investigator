package com.agentlab.investigator.tools;

import com.agentlab.investigator.workspace.WorkspaceService;
import com.agentlab.investigator.workspace.models.CodeSearchResponse;
import com.agentlab.investigator.workspace.models.CodeSnippetResponse;
import com.agentlab.investigator.workspace.models.MatchMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class SearchCodeTool {

    private static final Logger log =
            LoggerFactory.getLogger(SearchCodeTool.class);

    private final WorkspaceService workspaceService;

    public SearchCodeTool(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    @Tool(
            name = "searchCode",
            description = """
        Search source code in the configured workspace.

        The result contains search matches and a completeness status.

        COMPLETE:
        All discovered files within the configured search scope
        were successfully checked.

        PARTIAL:
        Some files were skipped or failed to read,
        or a file had more hits than returnedHits.
        The search result may be incomplete.

        TRUNCATED:
        The directory has more files than the scan limit,
        and it still has subdirectories.
        Content in those subdirectories was not read.
        directories lists each subdirectory path and its file count.
        Call searchCode again with one of those paths as relativePath.
        Results in the same response, if any, are only files that sit
        directly in the requested directory.
        Do not conclude that code is absent while completeness is TRUNCATED.

        Each result has a matchType, and results are sorted by it:
        DECLARATION (class / method / field / annotation / xml tag / sql ddl)
        comes first, then USAGE, then IMPORT, then COMMENT.
        Focus on DECLARATION lines to find where something is defined.

        fileHits lists every file that matched, with totalHits and
        returnedHits, sorted by totalHits descending. If returnedHits
        is smaller than totalHits, only the first returnedHits lines of
        that file were included and completeness is PARTIAL.

        Each result also carries an indent value (leading whitespace,
        tab counts as 4) which hints at nesting depth.

        To see the code around a hit, call readCode with the hit's
        filePath and lineNumber.

        Important:
        Do not conclude that code does not exist merely because
        the search returned zero matches.

        If hasNext is true, call searchCode again with the next page
        to see the remaining hits. Page changes do not scan new files.

        If the result is PARTIAL, the hits you have are incomplete.
        If the result is TRUNCATED, search a narrower path from directories.
        If completeness cannot be achieved, explicitly report
        that the investigation is incomplete.
        """

    )
    public CodeSearchResponse searchCode(
            @ToolParam(description = "Keyword to search for")
            String keyword,

            @ToolParam(
                    description = """
            Match mode. Default is literal.
            literal: case-insensitive substring match.
            whole_word: substring match, but the keyword must not be
            immediately followed or preceded by identifier characters
            (letter, digit, underscore, $). Use it to avoid matching
            getOrderList / getOrderById when searching getOrder.
            regex: the keyword is compiled as a Java regular expression,
            case-insensitive.
            """,
                    required = false
            )
            String matchMode,

            @ToolParam(
                    description = "Workspace-relative directory. Use '.' for the entire workspace.",
                    required = false
            )
            String relativePath,

            @ToolParam(
                    description = "Page number, starting from 1. Default is 1.",
                    required = false
            )
            Integer page,

            @ToolParam(
                    description = "Number of results per page. Default is 50, maximum is 100.",
                    required = false
            )
            Integer pageSize
    ) {
        log.info(
                "Tool called: searchCode, keyword={}, matchMode={}, relativePath={}, page={}, pageSize={}",
                keyword, matchMode, relativePath, page, pageSize
        );

        CodeSearchResponse response = workspaceService.searchCode(
                keyword,
                relativePath,
                page == null ? 1 : page,
                pageSize == null ? 50 : pageSize,
                parseMatchMode(matchMode)
        );

        log.info(
                "Tool completed: searchCode, page={}, totalMatches={}, " +
                        "returned={}, hasNext={}, matchedFiles={}, " +
                        "discoveredFiles={}, scannedFiles={}, scanTruncated={}, completeness={}",
                response.page(),
                response.totalMatches(),
                response.results().size(),
                response.hasNext(),
                response.matchedFiles(),
                response.discoveredFiles(),
                response.scannedFiles(),
                response.scanTruncated(),
                response.completeness()
        );

        return response;
    }

    private static MatchMode parseMatchMode(String matchMode) {
        if (matchMode == null || matchMode.isBlank()) {
            return MatchMode.LITERAL;
        }
        String normalized = matchMode.strip()
                .replace('-', '_')
                .replace(' ', '_')
                .toUpperCase(Locale.ROOT);
        try {
            return MatchMode.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Unsupported matchMode: " + matchMode
                            + ". Use literal, whole_word or regex."
            );
        }
    }

    @Tool(
            name = "readCode",
            description = """
        Read a range of lines from one file in the workspace.
        Lines keep their original indentation and carry 1-based line numbers.

        Use it after searchCode: take the filePath and lineNumber of a hit
        (preferably a DECLARATION line), set startLine a few lines before
        that line, and read the surrounding code to understand the logic.

        The response contains:
        - startLine / endLine: the range actually returned
        - totalLines: number of lines in the file
        - hasMoreBefore / hasMoreAfter: whether more lines exist
          before startLine or after endLine, so you can keep paging

        lineCount defaults to 50 and is capped at 200.
        Large files can still be read: only the requested line window
        is returned. If startLine is beyond the end of the file, lines
        is empty and totalLines tells you how long the file is.
        """
    )
    public CodeSnippetResponse readCode(
            @ToolParam(
                    description = "Workspace-relative file path, exactly as returned by searchCode"
            )
            String relativePath,

            @ToolParam(
                    description = "First line to read, 1-based. Default is 1.",
                    required = false
            )
            Integer startLine,

            @ToolParam(
                    description = "Number of lines to read. Default is 50, maximum is 200.",
                    required = false
            )
            Integer lineCount
    ) {
        log.info(
                "Tool called: readCode, relativePath={}, startLine={}, lineCount={}",
                relativePath, startLine, lineCount
        );

        CodeSnippetResponse response = workspaceService.readCodeLines(
                relativePath, startLine, lineCount
        );

        log.info(
                "Tool completed: readCode, startLine={}, endLine={}, totalLines={}, returned={}",
                response.startLine(),
                response.endLine(),
                response.totalLines(),
                response.lines().size()
        );

        return response;
    }
}
