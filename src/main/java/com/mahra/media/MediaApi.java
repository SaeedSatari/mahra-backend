package com.mahra.media;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** The only way other modules use media. Nothing outside this module touches object storage. */
public interface MediaApi {

    /** Verifies the media belongs to the user, is READY, matches the purpose and is not attached elsewhere. */
    void requireAttachable(UUID mediaId, UUID ownerUserId, MediaPurpose purpose);

    void markAttached(UUID mediaId);

    void markDetached(UUID mediaId);

    /** Signed URLs for READY media; unknown or unfinished ids are simply absent from the result. One query. */
    Map<UUID, MediaUrls> urls(Collection<UUID> mediaIds);
}
