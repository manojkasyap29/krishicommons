package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.GapsService;
import com.krishicommons.service.GlossaryService;
import com.krishicommons.service.NotificationService;
import com.krishicommons.service.OrganisationService;
import com.krishicommons.service.TranslationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The commons-wide surfaces added after the core loop proved out: notifications,
 * languages, the local terminology dictionary, organisation pages and the gaps board.
 */
@RestController
@RequestMapping("/api/v1")
public class CommonsController {

    private final NotificationService notifications;
    private final TranslationService translations;
    private final GlossaryService glossary;
    private final OrganisationService organisations;
    private final GapsService gaps;

    public CommonsController(NotificationService notifications, TranslationService translations,
                             GlossaryService glossary, OrganisationService organisations,
                             GapsService gaps) {
        this.notifications = notifications;
        this.translations = translations;
        this.glossary = glossary;
        this.organisations = organisations;
        this.gaps = gaps;
    }

    // ---------- notifications ----------

    @GetMapping("/notifications")
    public List<Dtos.NotificationView> notifications(@RequestParam(defaultValue = "30") int limit) {
        return notifications.list(limit);
    }

    @GetMapping("/notifications/unread-count")
    public Dtos.UnreadCount unreadCount() {
        return notifications.unreadCount();
    }

    @PostMapping("/notifications/{id}/read")
    public Dtos.NotificationView markRead(@PathVariable String id) {
        return notifications.markRead(id);
    }

    @PostMapping("/notifications/read-all")
    public Dtos.UnreadCount markAllRead() {
        return notifications.markAllRead();
    }

    // ---------- languages ----------

    @GetMapping("/languages")
    public List<Dtos.LanguageView> languages() {
        return translations.languages();
    }

    // ---------- local terminology ----------

    @GetMapping("/glossary")
    public List<Dtos.GlossaryView> glossary(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) String category,
                                            @RequestParam(required = false) String language) {
        return glossary.search(q, category, language);
    }

    @PostMapping("/glossary")
    public Dtos.GlossaryView addTerm(@Valid @RequestBody Dtos.GlossaryRequest body) {
        return glossary.add(body);
    }

    // ---------- organisations ----------

    @GetMapping("/organisations")
    public List<Dtos.OrganisationView> organisations() {
        return organisations.list();
    }

    @GetMapping("/organisations/{slug}")
    public Dtos.OrganisationDetail organisation(@PathVariable String slug) {
        return organisations.get(slug);
    }

    @GetMapping("/profiles/{handle}/organisations")
    public List<Dtos.OrganisationView> forProfile(@PathVariable String handle) {
        return organisations.forProfile(handle);
    }

    // ---------- knowledge gaps ----------

    @GetMapping("/gaps")
    public Dtos.GapsView gaps() {
        return gaps.gaps();
    }
}
