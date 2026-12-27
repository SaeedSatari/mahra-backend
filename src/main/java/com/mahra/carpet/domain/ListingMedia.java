package com.mahra.carpet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "carpet_listing_media")
public class ListingMedia {
    @Id
    private UUID id;
    private UUID mediaId;
    @Enumerated(EnumType.STRING)
    private MediaRole role;
    private int position;
    @Column(name = "is_primary")
    private boolean primaryImage;
    private Instant createdAt;
    @Version
    private Long version;

    protected ListingMedia() {}

    static ListingMedia of(UUID mediaId, MediaRole role, int position, boolean primary, Instant now) {
        ListingMedia m = new ListingMedia();
        m.id = UUID.randomUUID();
        m.mediaId = mediaId;
        m.role = role;
        m.position = position;
        m.primaryImage = primary;
        m.createdAt = now;
        return m;
    }

    void setPosition(int position) { this.position = position; }
    void setPrimaryImage(boolean primary) { this.primaryImage = primary; }

    public UUID mediaId() { return mediaId; }
    public MediaRole role() { return role; }
    public int position() { return position; }
    public boolean isPrimaryImage() { return primaryImage; }
}
