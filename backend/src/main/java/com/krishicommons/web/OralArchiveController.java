package com.krishicommons.web;

import com.krishicommons.dto.Dtos;
import com.krishicommons.service.OralArchiveService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The oral knowledge archive: recorded accounts with transcripts and translations. */
@RestController
@RequestMapping("/api/v1/oral-records")
public class OralArchiveController {

    private final OralArchiveService archive;

    public OralArchiveController(OralArchiveService archive) {
        this.archive = archive;
    }

    @GetMapping
    public List<Dtos.OralRecordView> search(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String language,
                                            @RequestParam(required = false) String tag) {
        return archive.search(q, status, language, tag);
    }

    @GetMapping("/recent")
    public List<Dtos.OralRecordView> recent() {
        return archive.recent();
    }

    @GetMapping("/{id}")
    public Dtos.OralRecordView get(@PathVariable String id) {
        return archive.get(id);
    }

    @PostMapping
    public Dtos.OralRecordView create(@Valid @RequestBody Dtos.OralRecordRequest body) {
        return archive.create(body);
    }

    @PatchMapping("/{id}")
    public Dtos.OralRecordView update(@PathVariable String id,
                                      @RequestBody Dtos.OralRecordRequest body) {
        return archive.update(id, body);
    }
}
