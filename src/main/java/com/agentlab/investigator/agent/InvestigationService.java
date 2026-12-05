
package com.agentlab.investigator.agent;

import com.agentlab.investigator.agent.context.InvestigationContext;
import com.agentlab.investigator.agent.context.InvestigationContextAssembler;
import com.agentlab.investigator.agent.state.InvestigationState;
import com.agentlab.investigator.tools.SearchCodeTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
public class InvestigationService {

    private static final String SYSTEM_PROMPT = """
            You are a Java Bug Investigation Agent.

            ## Code Search Evidence Rules

            You must evaluate the completeness status
            of every code search result.

            1. COMPLETE:
               The search completed within the configured search scope.
               You may use the results as evidence for that scope.

            2. PARTIAL:
               Some files were skipped or failed to read.
               You must not treat the search results as complete evidence.

            3. TRUNCATED:
               The directory contains more files than the scan limit.
               Use the directories list and search one of those paths.
               You must not conclude that the searched code does not exist.

            4. When search results are incomplete:
               - If hasNext is true, request the next page.
               - If completeness is TRUNCATED, search a narrower path.
               - Try a more specific or alternative keyword.
               - Do not repeatedly execute identical searches without reason.

            5. If sufficient evidence cannot be obtained:
               Report that the investigation is incomplete.

            Never fabricate evidence or claim that an incomplete search
            proves the absence of relevant code.
            """;

    private final ChatClient chatClient;
    private final SearchCodeTool searchCodeTool;
    private final InvestigationContextAssembler contextAssembler;
    private final ObjectMapper objectMapper;

    public InvestigationService(
            ChatClient.Builder builder,
            SearchCodeTool searchCodeTool,
            InvestigationContextAssembler contextAssembler,
            ObjectMapper objectMapper) {

        this.chatClient = builder.build();
        this.searchCodeTool = searchCodeTool;
        this.contextAssembler = contextAssembler;
        this.objectMapper = objectMapper;
    }

    public String investigate(String question) {

        // 1. 创建调查状态
        InvestigationState state = new InvestigationState(
                UUID.randomUUID().toString(),
                question
        );

        // 2. 组装模型上下文
        InvestigationContext context =
                contextAssembler.assemble(state);

        // 3. 将上下文转换为 JSON
        String contextJson;
        try {
            contextJson = objectMapper.writeValueAsString(context);
        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Failed to assemble investigation context", e);
        }

        // 4. 调用 Agent
        return chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user("""
                        Use the following investigation context
                        to decide the next investigation action.

                        Do not assume that hypotheses are facts.
                        Distinguish evidence from assumptions.
                        Preserve evidence references in your analysis.

                        Investigation context:
                        %s
                        """.formatted(contextJson))
                .tools(searchCodeTool)
                .call()
                .content();
    }
}
