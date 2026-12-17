package com.krishicommons.web;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.MediaAsset;
import com.krishicommons.dto.Dtos;
import com.krishicommons.service.MediaService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

@RestController
@RequestMapping("/api/v1/media")
public class MediaController {

    private final MediaService media;

    public MediaController(MediaService media) {
        this.media = media;
    }

    @PostMapping
    public Dtos.MediaView upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(value = "kind", required = false) String kind) {
        return media.upload(file, kind);
    }

    /** Polled by the client until status flips from "processing" to "ready". */
    @GetMapping("/{id}/status")
    public Dtos.MediaView status(@PathVariable String id) {
        return media.status(id);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> file(@PathVariable String id) {
        MediaAsset asset = media.entity(id);
        return serve(media.resolve(asset.storageKey), asset.contentType);
    }

    @GetMapping("/{id}/thumb")
    public ResponseEntity<Resource> thumb(@PathVariable String id) {
        MediaAsset asset = media.entity(id);
        String key = asset.thumbKey != null ? asset.thumbKey : asset.storageKey;
        String type = asset.thumbKey != null ? "image/jpeg" : asset.contentType;
        return serve(media.resolve(key), type);
    }

    private ResponseEntity<Resource> serve(Path path, String contentType) {
        if (!Files.exists(path)) {
            throw ApiException.notFound("That file");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        contentType == null ? "application/octet-stream" : contentType))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(new FileSystemResource(path));
    }
}
