package com.mahra.media.application;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** Port for S3-compatible object storage. */
public interface ObjectStore {
    record PresignedUpload(String url, Map<String, String> headers) {}

    record ObjectMeta(long size, String contentType) {}

    PresignedUpload presignPut(String key, String contentType, long size, Duration ttl);

    String presignGet(String key, Duration ttl, String downloadFilename);

    Optional<ObjectMeta> head(String key);

    byte[] read(String key);

    void put(String key, byte[] data, String contentType);

    void delete(String key);
}
