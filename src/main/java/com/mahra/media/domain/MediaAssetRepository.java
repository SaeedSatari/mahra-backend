package com.mahra.media.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MediaAssetRepository {
    MediaAsset save(MediaAsset asset);

    Optional<MediaAsset> findById(UUID id);

    List<MediaAsset> findAllById(Iterable<UUID> ids);

    void delete(MediaAsset asset);
}
