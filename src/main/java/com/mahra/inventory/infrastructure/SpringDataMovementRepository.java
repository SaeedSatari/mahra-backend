package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.InventoryMovement;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

interface SpringDataMovementRepository extends Repository<InventoryMovement, UUID> {
    InventoryMovement save(InventoryMovement movement);

    Page<InventoryMovement> findByListingId(UUID listingId, Pageable pageable);
}
