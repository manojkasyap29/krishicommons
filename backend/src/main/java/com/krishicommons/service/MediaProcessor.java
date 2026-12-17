package com.krishicommons.service;

import com.krishicommons.domain.MediaAsset;
import com.krishicommons.repo.MediaAssetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Iterator;

/**
 * The media worker. Runs on the bounded "mediaWorker" pool, never on a request thread.
 *
 * Images are decoded, scaled down to a sane maximum width, and re-encoded as JPEG at a
 * fixed quality. Re-encoding also drops all EXIF metadata, which is how GPS coordinates
 * are stripped from a photo taken on a phone — a privacy requirement, not an optimisation.
 *
 * Video is transcoded with ffmpeg when it is available on PATH; when it is not, the
 * original is served unchanged and the asset is still marked ready, so a missing system
 * dependency never breaks an upload.
 */
@Service
public class MediaProcessor {

    private static final Logger log = LoggerFactory.getLogger(MediaProcessor.class);

    private final MediaAssetRepository assets;
    private final Path root;
    private final int maxWidth;
    private final int thumbWidth;
    private final float quality;

    public MediaProcessor(MediaAssetRepository assets,
                          @Value("${krishi.media.dir}") String dir,
                          @Value("${krishi.media.image-max-width:1600}") int maxWidth,
                          @Value("${krishi.media.thumb-width:480}") int thumbWidth,
                          @Value("${krishi.media.jpeg-quality:0.82}") float quality) {
        this.assets = assets;
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        this.maxWidth = maxWidth;
        this.thumbWidth = thumbWidth;
        this.quality = quality;
    }

    @Async("mediaWorker")
    public void process(String assetId) {
        MediaAsset asset = assets.findById(assetId).orElse(null);
        if (asset == null) return;

        try {
            if ("audio".equals(asset.kind)) {
                processAudio(asset);
            } else if ("video".equals(asset.kind)) {
                processVideo(asset);
            } else {
                processImage(asset);
            }
            asset.status = "ready";
            asset.readyAt = Instant.now();
        } catch (Exception e) {
            log.warn("Media processing failed for {}: {}", assetId, e.getMessage());
            asset.status = "failed";
        }
        assets.save(asset);
    }

    private void processImage(MediaAsset asset) throws IOException {
        Path original = root.resolve(asset.storageKey);
        BufferedImage source = ImageIO.read(original.toFile());

        if (source == null) {
            // Nothing in the JDK could decode it (WebP, typically). Serve it as uploaded.
            asset.storedBytes = Files.size(original);
            return;
        }

        BufferedImage full = scaleToWidth(source, Math.min(maxWidth, source.getWidth()));
        BufferedImage thumb = scaleToWidth(source, Math.min(thumbWidth, source.getWidth()));

        Path fullPath = root.resolve(asset.id + ".jpg");
        Path thumbPath = root.resolve(asset.id + "_thumb.jpg");
        writeJpeg(full, fullPath);
        writeJpeg(thumb, thumbPath);

        asset.storageKey = fullPath.getFileName().toString();
        asset.thumbKey = thumbPath.getFileName().toString();
        asset.contentType = "image/jpeg";
        asset.width = full.getWidth();
        asset.height = full.getHeight();
        asset.storedBytes = Files.size(fullPath);

        Files.deleteIfExists(original);
    }

    /**
     * Spoken-word audio. Where ffmpeg exists we re-encode to 48 kbps mono, which is ample
     * for speech and often a fraction of the original — the difference between a recording
     * that loads on a village connection and one that does not. Without ffmpeg the original
     * is served unchanged rather than failing the upload.
     */
    private void processAudio(MediaAsset asset) throws IOException {
        Path original = root.resolve(asset.storageKey);

        if (!ffmpegAvailable()) {
            asset.storedBytes = Files.size(original);
            asset.durationSeconds = probeDuration(original);
            log.info("ffmpeg not found on PATH; serving recording {} as uploaded", asset.id);
            return;
        }

        Path out = root.resolve(asset.id + ".m4a");
        run("ffmpeg", "-y", "-i", original.toString(),
                "-vn", "-ac", "1", "-ar", "32000",
                "-c:a", "aac", "-b:a", "48k",
                "-movflags", "+faststart",
                out.toString());

        if (Files.exists(out) && Files.size(out) > 0) {
            asset.storageKey = out.getFileName().toString();
            asset.contentType = "audio/mp4";
            asset.storedBytes = Files.size(out);
            asset.durationSeconds = probeDuration(out);
            Files.deleteIfExists(original);
        } else {
            asset.storedBytes = Files.size(original);
            asset.durationSeconds = probeDuration(original);
        }
    }

    /** Duration in whole seconds via ffprobe, or 0 when it is unavailable. */
    private static int probeDuration(Path file) {
        try {
            Process p = new ProcessBuilder("ffprobe", "-v", "error",
                    "-show_entries", "format=duration",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    file.toString()).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).trim();
            p.waitFor(20, java.util.concurrent.TimeUnit.SECONDS);
            return (int) Math.round(Double.parseDouble(out.split("\s+")[0]));
        } catch (Exception e) {
            return 0;
        }
    }

    private void processVideo(MediaAsset asset) throws IOException {
        Path original = root.resolve(asset.storageKey);

        if (!ffmpegAvailable()) {
            asset.storedBytes = Files.size(original);
            log.info("ffmpeg not found on PATH; serving video {} as uploaded", asset.id);
            return;
        }

        Path out = root.resolve(asset.id + ".mp4");
        Path poster = root.resolve(asset.id + "_thumb.jpg");

        run("ffmpeg", "-y", "-i", original.toString(),
                "-vf", "scale='min(1280,iw)':-2",
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "28",
                "-c:a", "aac", "-b:a", "96k",
                "-movflags", "+faststart",
                out.toString());

        run("ffmpeg", "-y", "-i", original.toString(), "-vframes", "1",
                "-vf", "scale='min(480,iw)':-2", poster.toString());

        if (Files.exists(out)) {
            asset.storageKey = out.getFileName().toString();
            asset.contentType = "video/mp4";
            asset.storedBytes = Files.size(out);
            if (Files.exists(poster)) asset.thumbKey = poster.getFileName().toString();
            Files.deleteIfExists(original);
        } else {
            asset.storedBytes = Files.size(original);
        }
    }

    private static BufferedImage scaleToWidth(BufferedImage source, int targetWidth) {
        int width = Math.max(1, targetWidth);
        int height = Math.max(1, (int) Math.round(source.getHeight() * (width / (double) source.getWidth())));

        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return out;
    }

    private void writeJpeg(BufferedImage image, Path target) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) throw new IOException("No JPEG writer available");

        ImageWriter writer = writers.next();
        ImageWriteParam params = writer.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(quality);

        File file = target.toFile();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
    }

    private static boolean ffmpegAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version")
                    .redirectErrorStream(true).start();
            boolean done = p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
            return done && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void run(String... command) throws IOException {
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            p.getInputStream().readAllBytes();
            p.waitFor(5, java.util.concurrent.TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Transcode interrupted", e);
        }
    }
}
