package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.ContentService;
import com.krishicommons.service.ExportService;
import com.krishicommons.service.KnowledgeService;
import com.krishicommons.service.TranslationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/knowledge-cards")
public class KnowledgeController {

    private final KnowledgeService knowledge;
    private final ContentService content;
    private final TranslationService translations;
    private final ExportService exports;

    public KnowledgeController(KnowledgeService knowledge, ContentService content,
                               TranslationService translations, ExportService exports) {
        this.knowledge = knowledge;
        this.content = content;
        this.translations = translations;
        this.exports = exports;
    }

    @GetMapping
    public Dtos.PageView<Dtos.KnowledgeCardView> search(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String evidence,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return knowledge.search(status, evidence, tag, q, page, size);
    }

    @GetMapping("/featured")
    public List<Dtos.KnowledgeCardView> featured() {
        return knowledge.featured();
    }

    @GetMapping("/saved")
    public List<Dtos.KnowledgeCardView> saved() {
        return knowledge.saved();
    }

    @GetMapping("/{id}")
    public Dtos.KnowledgeCardView get(@PathVariable String id) {
        return knowledge.get(id);
    }

    /** The signature workflow: a discussion becomes durable, cited knowledge. */
    @PostMapping("/from-post/{postId}")
    public Dtos.KnowledgeCardView convert(@PathVariable String postId,
                                          @Valid @RequestBody Dtos.ConvertToCardRequest body) {
        return knowledge.convertFromPost(postId, body);
    }

    /** The same distillation workflow, starting from a recorded account. */
    @PostMapping("/from-oral/{recordId}")
    public Dtos.KnowledgeCardView convertFromOral(@PathVariable String recordId,
                                                  @Valid @RequestBody Dtos.ConvertToCardRequest body) {
        return knowledge.convertFromOral(recordId, body);
    }

    @PatchMapping("/{id}")
    public Dtos.KnowledgeCardView update(@PathVariable String id,
                                         @RequestBody Dtos.UpdateCardRequest body) {
        return knowledge.update(id, body);
    }

    @PostMapping("/{id}/save")
    public Dtos.SaveResponse save(@PathVariable String id) {
        return content.toggleSave("knowledge_card", id);
    }

    // ---------- translations ----------

    @GetMapping("/{id}/translations")
    public List<Dtos.TranslationView> translations(@PathVariable String id) {
        return translations.forCard(id);
    }

    @PostMapping("/{id}/translations")
    public Dtos.TranslationView addTranslation(@PathVariable String id,
                                               @Valid @RequestBody Dtos.TranslationRequest body) {
        return translations.add(id, body);
    }

    @PatchMapping("/translations/{translationId}")
    public Dtos.TranslationView updateTranslation(@PathVariable String translationId,
                                                  @RequestBody Dtos.TranslationRequest body) {
        return translations.update(translationId, body);
    }

    // ---------- open-knowledge export ----------

    @GetMapping("/{id}/export")
    public ResponseEntity<?> export(@PathVariable String id,
                                    @RequestParam(defaultValue = "md") String format) {
        String filename = "krishi-commons-" + id.substring(0, 8);

        if ("json".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + filename + ".json\"")
                    .body(exports.json(id));
        }

        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("text/markdown; charset=utf-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + ".md\"")
                .body(exports.markdown(id));
    }
}
