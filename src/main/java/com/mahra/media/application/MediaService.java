package com.mahra.media.application;

import com.mahra.media.MediaApi;
import com.mahra.media.MediaPurpose;
import com.mahra.media.MediaUrls;
import com.mahra.media.application.MediaViews.MediaView;
import com.mahra.media.application.MediaViews.UploadInstruction;
import com.mahra.media.domain.MediaAsset;
import com.mahra.media.domain.MediaAssetRepository;
import com.mahra.media.domain.MediaStatus;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import com.mahra.shared.infrastructure.MahraProperties;
import com.mahra.shared.security.RateLimiter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Upload flow: initUpload (presigned PUT) -> client uploads straight to storage -> complete (server verifies size,
 * real content type, malware scan, decodes images and creates variants). Storage I/O happens outside DB transactions.
 */
@Service
public class MediaService implements MediaApi {
    private static final Logger log = LoggerFactory.getLogger(MediaService.class);
    private static final Map<MediaPurpose, Set<String>> ALLOWED_TYPES = Map.of(
            MediaPurpose.LISTING_IMAGE, Set.of("image/jpeg", "image/png"),
            MediaPurpose.LISTING_DOCUMENT, Set.of("application/pdf", "image/jpeg", "image/png"));

    private final MediaAssetRepository assets;
    private final ObjectStore store;
    private final ImageProcessor images;
    private final MalwareScanner scanner;
    private final RateLimiter limiter;
    private final AuditLog audit;
    private final MahraProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    MediaService(MediaAssetRepository assets, ObjectStore store, ImageProcessor images, MalwareScanner scanner,
                 RateLimiter limiter, AuditLog audit, MahraProperties props, Clock clock,
                 PlatformTransactionManager tm) {
        this.assets = assets;
        this.store = store;
        this.images = images;
        this.scanner = scanner;
        this.limiter = limiter;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
    }

    public UploadInstruction initUpload(UUID userId, String filename, String contentType, long sizeBytes,
                                        MediaPurpose purpose) {
        if (!limiter.tryAcquire("media-init:" + userId, props.media().maxUploadInitsPerHour(), Duration.ofHours(1))) {
            throw new MahraException(ErrorType.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many uploads. Try again later.");
        }
        String type = contentType == null ? "" : contentType.trim().toLowerCase();
        if (!ALLOWED_TYPES.get(purpose).contains(type)) {
            throw new MahraException(ErrorType.VALIDATION, "UNSUPPORTED_MEDIA_TYPE",
                    "Allowed types for this upload: " + String.join(", ", ALLOWED_TYPES.get(purpose)));
        }
        if (sizeBytes > maxBytes(purpose)) {
            throw new MahraException(ErrorType.VALIDATION, "FILE_TOO_LARGE",
                    "The file exceeds the maximum size of " + maxBytes(purpose) + " bytes.");
        }
        MediaAsset asset = tx.execute(s -> assets.save(
                MediaAsset.pending(userId, purpose, sanitize(filename), type, sizeBytes, clock.instant())));
        Duration ttl = props.media().uploadUrlTtl();
        var presigned = store.presignPut(asset.originalKey(), type, sizeBytes, ttl);
        return new UploadInstruction(asset.id(), presigned.url(), "PUT", presigned.headers(),
                clock.instant().plus(ttl));
    }

    public MediaView complete(UUID userId, UUID mediaId) {
        MediaAsset asset = tx.execute(s -> loadOwned(userId, mediaId));
        if (asset.status() == MediaStatus.READY) {
            return view(asset);
        }
        if (asset.status() == MediaStatus.FAILED) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "MEDIA_FAILED",
                    "This upload failed (" + asset.failureReason() + "). Start a new upload.");
        }
        var meta = store.head(asset.originalKey()).orElseThrow(() ->
                new MahraException(ErrorType.UNPROCESSABLE, "UPLOAD_NOT_FOUND", "The file has not been uploaded yet."));
        if (meta.size() != asset.declaredSize() || meta.size() > maxBytes(asset.purpose())) {
            throw reject(asset, "SIZE_MISMATCH", "The uploaded file size does not match the declaration.");
        }
        byte[] data = store.read(asset.originalKey());
        String detected = detectType(data);
        if (detected == null || !detected.equals(asset.contentType())) {
            throw reject(asset, "CONTENT_MISMATCH", "The file content does not match its declared type.");
        }
        if (!scanner.isClean(data)) {
            throw reject(asset, "MALWARE_DETECTED", "The file was rejected by the security scan.");
        }
        Integer width = null;
        Integer height = null;
        if (asset.purpose() == MediaPurpose.LISTING_IMAGE) {
            try {
                var processed = images.process(data);
                width = processed.width();
                height = processed.height();
                store.put(asset.thumbKey(), processed.thumb(), "image/jpeg");
                store.put(asset.largeKey(), processed.large(), "image/jpeg");
            } catch (ImageProcessor.InvalidImageException e) {
                throw reject(asset, "INVALID_IMAGE", e.getMessage());
            }
        }
        final Integer w = width;
        final Integer h = height;
        final String sha = sha256(data);
        MediaAsset ready = tx.execute(s -> {
            MediaAsset a = loadOwned(userId, mediaId);
            a.markReady(data.length, w, h, sha, clock.instant());
            return a;
        });
        audit.record(userId, "MEDIA_UPLOADED", "MEDIA", mediaId.toString(), Map.of("purpose", ready.purpose().name()));
        return view(ready);
    }

    public MediaView get(UUID userId, UUID mediaId) {
        MediaAsset asset = tx.execute(s -> loadOwned(userId, mediaId));
        return view(asset);
    }

    public void delete(UUID userId, UUID mediaId) {
        MediaAsset asset = tx.execute(s -> loadOwned(userId, mediaId));
        if (asset.isAttached()) {
            throw new MahraException(ErrorType.CONFLICT, "MEDIA_IN_USE", "Remove the file from its listing first.");
        }
        tx.executeWithoutResult(s -> assets.delete(loadOwned(userId, mediaId)));
        deleteObjects(asset);
    }

    // ---- MediaApi (called by other modules inside their own transactions)

    @Override
    @Transactional(readOnly = true)
    public void requireAttachable(UUID mediaId, UUID ownerUserId, MediaPurpose purpose) {
        MediaAsset a = loadOwned(ownerUserId, mediaId);
        if (a.purpose() != purpose) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "MEDIA_PURPOSE_MISMATCH",
                    "This file was uploaded for a different purpose.");
        }
        if (a.status() != MediaStatus.READY) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "MEDIA_NOT_READY", "The file has not finished uploading.");
        }
        if (a.isAttached()) {
            throw new MahraException(ErrorType.CONFLICT, "MEDIA_ALREADY_ATTACHED", "This file is already in use.");
        }
    }

    @Override
    @Transactional
    public void markAttached(UUID mediaId) {
        assets.findById(mediaId).orElseThrow(MediaService::notFound).attach(clock.instant());
    }

    @Override
    @Transactional
    public void markDetached(UUID mediaId) {
        assets.findById(mediaId).ifPresent(a -> a.detach(clock.instant()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, MediaUrls> urls(Collection<UUID> mediaIds) {
        Map<UUID, MediaUrls> result = new HashMap<>();
        if (mediaIds.isEmpty()) {
            return result;
        }
        Duration ttl = props.media().downloadUrlTtl();
        for (MediaAsset a : assets.findAllById(mediaIds)) {
            if (a.status() == MediaStatus.READY) {
                result.put(a.id(), urlsFor(a, ttl));
            }
        }
        return result;
    }

    // ---- internals

    private MediaView view(MediaAsset a) {
        MediaUrls urls = a.status() == MediaStatus.READY ? urlsFor(a, props.media().downloadUrlTtl()) : null;
        return new MediaView(a.id(), a.purpose(), a.status().name(), a.contentType(), a.sizeBytes(), a.width(),
                a.height(), a.isAttached(), a.failureReason(), urls);
    }

    private MediaUrls urlsFor(MediaAsset a, Duration ttl) {
        String download = store.presignGet(a.originalKey(), ttl, a.originalFilename());
        if (a.purpose() == MediaPurpose.LISTING_IMAGE) {
            return new MediaUrls(store.presignGet(a.thumbKey(), ttl, null), store.presignGet(a.largeKey(), ttl, null),
                    download);
        }
        return new MediaUrls(null, null, download);
    }

    /** Marks the upload failed, removes the stored object, and returns the exception for the caller to throw. */
    private MahraException reject(MediaAsset asset, String reason, String message) {
        tx.executeWithoutResult(s -> loadOwned(asset.ownerUserId(), asset.id()).markFailed(reason, clock.instant()));
        deleteObjects(asset);
        audit.record(asset.ownerUserId(), "MEDIA_REJECTED", "MEDIA", asset.id().toString(), Map.of("reason", reason));
        return new MahraException(ErrorType.UNPROCESSABLE, reason, message);
    }

    private void deleteObjects(MediaAsset asset) {
        try {
            store.delete(asset.originalKey());
            store.delete(asset.thumbKey());
            store.delete(asset.largeKey());
        } catch (RuntimeException e) {
            log.warn("Could not delete objects for media {}: {}", asset.id(), e.getClass().getSimpleName());
        }
    }

    private MediaAsset loadOwned(UUID userId, UUID mediaId) {
        return assets.findById(mediaId).filter(a -> a.ownerUserId().equals(userId)).orElseThrow(MediaService::notFound);
    }

    private long maxBytes(MediaPurpose purpose) {
        return purpose == MediaPurpose.LISTING_IMAGE ? props.media().maxImageBytes() : props.media().maxDocumentBytes();
    }

    /** Detects the real type from magic bytes; never trusts the extension or declared Content-Type. */
    static String detectType(byte[] d) {
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return "image/png";
        }
        if (d.length > 5 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F' && d[4] == '-') {
            return "application/pdf";
        }
        return null;
    }

    static String sanitize(String filename) {
        String name = filename == null ? "file" : filename.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (name.isEmpty()) {
            name = "file";
        }
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static MahraException notFound() {
        return new MahraException(ErrorType.NOT_FOUND, "NOT_FOUND", "Resource not found.");
    }
}
