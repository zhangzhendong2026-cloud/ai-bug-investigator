package com.agentlab.investigator.web;

import com.agentlab.investigator.agent.InvestigationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai")
public class AiChatController {

    @Autowired
    private  InvestigationService investigationService;

    public AiChatController(
            InvestigationService investigationService
           ) {
        this.investigationService = investigationService;
    }

    @GetMapping("/chat")
    public String chat(@RequestParam String message) {
        return investigationService.investigate(message);
    }
}
