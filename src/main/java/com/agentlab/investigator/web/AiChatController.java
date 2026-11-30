package com.agentlab.investigator.web;

import com.agentlab.investigator.tools.SearchCodeTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai")
public class AiChatController {
    private static String systemPrompt = """
            ## Code Search Evidence Rules
                       \s
            You must evaluate the completeness status of every code search result.
                       \s
            1. COMPLETE:
               The search completed within the configured search scope.
               You may use the results as evidence for that scope.
                       \s
            2. PARTIAL:
               Some files were skipped or failed to read.
               You must not treat the search results as complete evidence.
                       \s
            3. TRUNCATED:
               The directory contains more files than the scan limit.
               Subdirectory contents were not read.
               Use the directories list and search one of those paths.
               You must not conclude that the searched code does not exist.
                       \s
            4. When search results are incomplete:
               - If hasNext is true, request the next page for the remaining hits.
               - If completeness is TRUNCATED, search a path from directories.
               - Try a more specific or alternative keyword.
               - Use other available evidence when appropriate.
               - Do not repeatedly execute identical searches without a reason.
                       \s
            5. If sufficient evidence cannot be obtained:
               Report that the investigation is incomplete.
                       \s
            Never fabricate evidence or claim that an incomplete search
            proves the absence of relevant code.
           \s""";
    private final ChatClient chatClient;
    private final SearchCodeTool searchCodeTool;

    public AiChatController(
            ChatClient.Builder builder,
            SearchCodeTool searchCodeTool) {

        this.chatClient = builder.build();
        this.searchCodeTool = searchCodeTool;
    }

    @GetMapping("/chat")
    public String chat(@RequestParam String message) {

        return chatClient.prompt()
                .system(systemPrompt)
                .user(message)
                .tools(searchCodeTool)
                .call()
                .content();
    }
}
