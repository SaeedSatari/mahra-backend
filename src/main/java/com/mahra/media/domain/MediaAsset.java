package com.mahra.media.domain;

import com.mahra.media.MediaPurpose;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "media_assets")
public class MediaAsset {
    @Id
    private UUID id;
    private UUID ownerUserId;
    @Enumerated(EnumType.STRING)
    private MediaPurpose purpose;
    private String originalFilename;
    private String contentType;
    private long declaredSize;
    private Long sizeBytes;
    @Enumerated(EnumType.STRING)
    private MediaStatus status;
    @Enumerated(EnumType.STRING)
    private MediaVisibility visibility;
    private Integer width;
    private Integer height;
    private String sha256;
    private String objectPrefix;
    private boolean attached;
    private String failureReason;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected MediaAsset() {}

    public static MediaAsset pending(UUID ownerUserId, MediaPurpose purpose, String filename, String contentType,
                                     long declaredSize, Instant now) {
        MediaAsset a = new MediaAsset();
        a.id = UUID.randomUUID();
        a.ownerUserId = ownerUserId;
        a.purpose = purpose;
        a.originalFilename = filename;
        a.contentType = contentType;
        a.declaredSize = declaredSize;
        a.status = MediaStatus.PENDING_UPLOAD;
        a.visibility = purpose == MediaPurpose.LISTING_IMAGE ? MediaVisibility.PUBLIC : MediaVisibility.PRIVATE;
        a.objectPrefix = "media/" + ownerUserId + "/" + a.id;
        a.createdAt = now;
        a.updatedAt = now;
        return a;
    }

    public UUID id() { return id; }
    public UUID ownerUserId() { return ownerUserId; }
    public MediaPurpose purpose() { return purpose; }
    public String originalFilename() { return originalFilename; }
    public String contentType() { return contentType; }
    public long declaredSize() { return declaredSize; }
    public Long sizeBytes() { return sizeBytes; }
    public MediaStatus status() { return status; }
    public Integer width() { return width; }
    public Integer height() { return height; }
    public boolean isAttached() { return attached; }
    public String failureReason() { return failureReason; }
    public String originalKey() { return objectPrefix + "/original"; }
    public String thumbKey() { return objectPrefix + "/thumb.jpg"; }
    public String largeKey() { return objectPrefix + "/large.jpg"; }

    public void markReady(long size, Integer width, Integer height, String sha256, Instant now) {
        this.status = MediaStatus.READY;
        this.sizeBytes = size;
        this.width = width;
        this.height = height;
        this.sha256 = sha256;
        this.updatedAt = now;
    }

    public void markFailed(String reason, Instant now) {
        this.status = MediaStatus.FAILED;
        this.failureReason = reason;
        this.updatedAt = now;
    }

    public void attach(Instant now) {
        if (status != MediaStatus.READY) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "MEDIA_NOT_READY", "The file has not finished uploading.");
        }
        if (attached) {
            throw new MahraException(ErrorType.CONFLICT, "MEDIA_ALREADY_ATTACHED", "This file is already in use.");
        }
        this.attached = true;
        this.updatedAt = now;
    }

    public void detach(Instant now) {
        this.attached = false;
        this.updatedAt = now;
    }
}
