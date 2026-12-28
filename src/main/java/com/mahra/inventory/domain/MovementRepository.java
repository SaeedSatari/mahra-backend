package com.mahra.inventory.domain;

import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import java.util.UUID;

public interface MovementRepository {
    InventoryMovement save(InventoryMovement movement);

    PageResult<InventoryMovement> findByListing(UUID listingId, PageQuery page);
}
