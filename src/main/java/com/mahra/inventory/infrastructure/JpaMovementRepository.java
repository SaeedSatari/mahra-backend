package com.mahra.inventory.infrastructure;

import com.mahra.inventory.domain.InventoryMovement;
import com.mahra.inventory.domain.MovementRepository;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class JpaMovementRepository implements MovementRepository {
    private final SpringDataMovementRepository jpa;

    JpaMovementRepository(SpringDataMovementRepository jpa) {
        this.jpa = jpa;
    }

    @Override public InventoryMovement save(InventoryMovement m) { return jpa.save(m); }

    @Override
    public PageResult<InventoryMovement> findByListing(UUID listingId, PageQuery page) {
        Page<InventoryMovement> p = jpa.findByListingId(listingId,
                PageRequest.of(page.page(), page.size(), Sort.by(Sort.Direction.DESC, "createdAt")));
        return new PageResult<>(p.getContent(), p.getTotalElements(), page.page(), page.size());
    }
}
