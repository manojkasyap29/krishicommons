package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.MediaAsset;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import com.krishicommons.repo.MediaAssetRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;

/**
 * Upload intake. This method stays fast on purpose: it validates, writes the original to
 * the storage directory, records the asset as "processing" and hands the slow work to the
 * media worker. Compressing on the request thread would hold a Tomcat worker for seconds
 * and is the quickest way to make a 100-user site feel broken.
 */
@Service
public class MediaService {

    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final Set<String> VIDEO_TYPES = Set.of("video/mp4", "video/quicktime", "video/webm");
    private static final Set<String> AUDIO_TYPES = Set.of(
            "audio/mpeg", "audio/mp4", "audio/ogg", "audio/wav", "audio/webm");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    /** Spoken-word recordings are long but low bitrate; this holds roughly an hour. */
    private static final long MAX_AUDIO_BYTES = 40L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 25L * 1024 * 1024;

    private final MediaAssetRepository assets;
    private final MediaProcessor processor;
    private final AuthService auth;
    private final Path root;

    public MediaService(MediaAssetRepository assets, MediaProcessor processor, AuthService auth,
                        @Value("${krishi.media.dir}") String dir) {
        this.assets = assets;
        this.processor = processor;
        this.auth = auth;
        this.root = Paths.get(dir).toAbsolutePath().normalize();
    }

    @Transactional
    public Dtos.MediaView upload(MultipartFile file, String kindHint) {
        Profile owner = auth.requireProfile();

        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose a file to upload.");
        }

        byte[] head = readHead(file);
        String detected = sniff(head);
        if (detected == null) {
            throw ApiException.badRequest(
                    "That file type is not supported. Use a JPEG, PNG, MP4, or an "
                            + "MP3, M4A, WAV, OGG or WebM recording.");
        }

        /*
         * Magic bytes decide which containers are allowed; the client hint only picks the
         * handling path inside an already-allowed one. WebM and MP4 can each carry audio
         * or video and the header alone does not say which, so a recorder declares it.
         */
        boolean audioHinted = "audio".equalsIgnoreCase(kindHint);
        if (audioHinted && "video/webm".equals(detected)) detected = "audio/webm";

        boolean isAudio = AUDIO_TYPES.contains(detected);
        boolean isVideo = !isAudio && VIDEO_TYPES.contains(detected);

        long limit = isAudio ? MAX_AUDIO_BYTES : isVideo ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES;
        if (file.getSize() > limit) {
            String what = isAudio ? "recordings" : isVideo ? "videos" : "images";
            throw ApiException.badRequest("Keep " + what + " under "
                    + (limit / (1024 * 1024)) + " MB.");
        }

        MediaAsset asset = new MediaAsset();
        asset.ownerId = owner.id;
        asset.originalFilename = sanitize(file.getOriginalFilename());
        asset.contentType = detected;
        asset.kind = isAudio ? "audio" : isVideo ? "video" : "image";
        asset.originalBytes = file.getSize();
        asset.status = "processing";

        try {
            Files.createDirectories(root);
            Path original = root.resolve(asset.id + ".orig");
            file.transferTo(original);
            asset.storageKey = original.getFileName().toString();
        } catch (IOException e) {
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                    "upload_failed", "We could not save that file. Please try again.");
        }

        assets.save(asset);

        // Hand off to the worker pool and return immediately.
        processor.process(asset.id);

        return Mapper.media(asset);
    }

    @Transactional(readOnly = true)
    public Dtos.MediaView status(String id) {
        return Mapper.media(assets.findById(id)
                .orElseThrow(() -> ApiException.notFound("That upload")));
    }

    @Transactional(readOnly = true)
    public MediaAsset entity(String id) {
        return assets.findById(id).orElseThrow(() -> ApiException.notFound("That upload"));
    }

    public Path resolve(String key) {
        Path candidate = root.resolve(key).normalize();
        if (!candidate.startsWith(root)) {
            throw ApiException.badRequest("Invalid media path.");
        }
        return candidate;
    }

    private static byte[] readHead(MultipartFile file) {
        try (var in = file.getInputStream()) {
            byte[] head = new byte[16];
            int read = in.read(head);
            if (read < 0) return new byte[0];
            return head;
        } catch (IOException e) {
            throw ApiException.badRequest("We could not read that file.");
        }
    }

    /**
     * Content type is taken from the file's magic bytes, never from the client-supplied
     * header or the extension — both are trivially spoofed.
     */
    private static String sniff(byte[] h) {
        if (h.length < 12) return null;

        if ((h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if ((h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') {
            return "image/png";
        }
        if (h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F') {
            if (h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return "image/webp";
            if (h[8] == 'W' && h[9] == 'A' && h[10] == 'V' && h[11] == 'E') return "audio/wav";
            return null;
        }
        if (h[0] == 'O' && h[1] == 'g' && h[2] == 'g' && h[3] == 'S') {
            return "audio/ogg";
        }
        if (h[0] == 'I' && h[1] == 'D' && h[2] == '3') {
            return "audio/mpeg";
        }
        // Bare MPEG audio frame sync, for files written without an ID3 header.
        if ((h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0) {
            return "audio/mpeg";
        }
        if (h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p') {
            // The brand distinguishes an audio-only MP4 container from a video one.
            String brand = new String(new char[] {(char) h[8], (char) h[9], (char) h[10], (char) h[11]});
            if (brand.startsWith("M4A") || brand.startsWith("M4B")) return "audio/mp4";
            return "video/mp4";
        }
        if ((h[0] & 0xFF) == 0x1A && (h[1] & 0xFF) == 0x45 && (h[2] & 0xFF) == 0xDF
                && (h[3] & 0xFF) == 0xA3) {
            // Matroska/WebM holds either; the caller declares which track it recorded.
            return "video/webm";
        }
        return null;
    }

    private static String sanitize(String name) {
        if (name == null || name.isBlank()) return "upload";
        String cleaned = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return cleaned.length() > 80 ? cleaned.substring(cleaned.length() - 80) : cleaned;
    }
}
