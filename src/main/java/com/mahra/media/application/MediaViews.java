package com.mahra.media.application;

import com.mahra.media.MediaPurpose;
import com.mahra.media.MediaUrls;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class MediaViews {
    private MediaViews() {}

    public record UploadInstruction(UUID mediaId, String uploadUrl, String method, Map<String, String> headers,
                                    Instant expiresAt) {}

    public record MediaView(UUID id, MediaPurpose purpose, String status, String contentType, Long sizeBytes,
                            Integer width, Integer height, boolean attached, String failureReason, MediaUrls urls) {}
}
