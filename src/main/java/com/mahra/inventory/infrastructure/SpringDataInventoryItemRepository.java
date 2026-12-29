package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.InventoryItem;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface SpringDataInventoryItemRepository extends Repository<InventoryItem, UUID> {
    InventoryItem save(InventoryItem item);

    Optional<InventoryItem> findByListingId(UUID listingId);

    boolean existsByListingId(UUID listingId);

    List<InventoryItem> findByListingIdIn(Collection<UUID> listingIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItem i where i.listingId = :listingId")
    Optional<InventoryItem> lockByListingId(@Param("listingId") UUID listingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItem i where i.id = :id")
    Optional<InventoryItem> lockById(@Param("id") UUID id);
}
