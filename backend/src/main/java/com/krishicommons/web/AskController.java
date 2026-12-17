package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.AiService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * The answering endpoint.
 *
 * Reads are public like the rest of the platform: someone should be able to ask a
 * question before deciding whether to make an account. Signing in only improves the
 * answer, because the profile supplies the district and language.
 */
@RestController
@RequestMapping("/api/v1")
public class AskController {

    private final AiService ai;

    public AskController(AiService ai) {
        this.ai = ai;
    }

    @PostMapping("/ask")
    public Map<String, Object> ask(@Valid @RequestBody Dtos.AskRequest request) {
        return ai.ask(request);
    }

    @GetMapping("/ask/health")
    public Map<String, Object> health() {
        return ai.health();
    }
}
