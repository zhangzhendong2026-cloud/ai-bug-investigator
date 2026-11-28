package com.agentlab.investigator.tools;

import com.agentlab.investigator.workspace.WorkspaceService;
import com.agentlab.investigator.workspace.models.CodeSearchResponse;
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
        Some files were skipped or failed to read.
        The search result may be incomplete.

        TRUNCATED:
        The file scanning limit was reached.
        The search result is incomplete.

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

        Important:
        Do not conclude that code does not exist merely because
        the search returned zero matches.

        If the result is PARTIAL or TRUNCATED, consider narrowing
        the search path or changing the search keyword.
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
}
