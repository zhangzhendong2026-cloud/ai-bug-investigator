package com.agentlab.investigator.agent.context;

import com.agentlab.investigator.agent.enums.StepStatusEnum;
import com.agentlab.investigator.agent.state.InvestigationState;
import org.springframework.stereotype.Component;
import com.agentlab.investigator.agent.state.InvestigationStep;
import java.util.List;

@Component
public class InvestigationContextAssembler {

    public InvestigationContext assemble(
            InvestigationState state) {

        List<String> completed = state.getSteps()
                .stream()
                .filter(s -> s.getStatus() == StepStatusEnum.COMPLETED)
                .map(InvestigationStep::getDescription)
                .toList();

        List<String> pending = state.getSteps()
                .stream()
                .filter(s -> s.getStatus() == StepStatusEnum.PENDING)
                .map(InvestigationStep::getDescription)
                .toList();

        return new InvestigationContext(
                state.getInvestigationId(),
                state.getUserQuestion(),
                "继续调查当前 Bug 的根因",
                completed,
                List.of(), // 下一步接入 EvidenceRepository
                pending
        );
    }
}
