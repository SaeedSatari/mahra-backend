package com.mahra.inventory.api;

import com.mahra.inventory.InventoryApi;
import com.mahra.inventory.ReservationInfo;
import com.mahra.inventory.application.InventoryManagementService;
import com.mahra.inventory.application.InventoryService;
import com.mahra.inventory.application.InventoryViews.AvailabilityView;
import com.mahra.inventory.application.InventoryViews.InventoryView;
import com.mahra.inventory.application.InventoryViews.MovementView;
import com.mahra.inventory.domain.InventoryModel;
import com.mahra.shared.domain.PageQuery;
import com.mahra.shared.domain.PageResult;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Inventory")
class InventoryController {
    private final InventoryManagementService management;
    private final InventoryService inventory;
    private final InventoryApi inventoryApi;

    InventoryController(InventoryManagementService management, InventoryService inventory, InventoryApi inventoryApi) {
        this.management = management;
        this.inventory = inventory;
        this.inventoryApi = inventoryApi;
    }

    record ConfigureRequest(@NotNull InventoryModel model, @Min(0) @Max(100000) Integer quantity,
                            @Min(1) @Max(730) Integer leadTimeDays, @Size(max = 300) String reason) {}

    record ReserveRequest(@Min(1) @Max(100) Integer quantity) {}

    @GetMapping("/carpet-listings/{id}/availability")
    @Operation(summary = "Public availability of an approved listing")
    AvailabilityView availability(@PathVariable UUID id) {
        return management.publicAvailability(id);
    }

    @GetMapping("/carpet-listings/{id}/inventory")
    InventoryView inventory(@PathVariable UUID id) {
        return management.view(CurrentUser.id(), id);
    }

    @PutMapping("/carpet-listings/{id}/inventory")
    @Operation(summary = "Configure stock: UNIQUE (0 or 1), STOCKED (quantity) or MADE_TO_ORDER (lead time)")
    InventoryView configure(@PathVariable UUID id, @Valid @RequestBody ConfigureRequest r) {
        return management.configure(CurrentUser.id(), id, r.model(), r.quantity(), r.leadTimeDays(), r.reason());
    }

    @GetMapping("/carpet-listings/{id}/inventory/movements")
    PageResult<MovementView> movements(@PathVariable UUID id, @RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) Integer size) {
        return management.movements(CurrentUser.id(), id, PageQuery.of(page, size));
    }

    @PostMapping("/carpet-listings/{id}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Hold an item for a limited time (idempotent per buyer and listing)")
    ReservationInfo reserve(@PathVariable UUID id, @Valid @RequestBody(required = false) ReserveRequest r) {
        int quantity = r == null || r.quantity() == null ? 1 : r.quantity();
        return inventoryApi.reserve(id, CurrentUser.id(), quantity);
    }

    @DeleteMapping("/reservations/{reservationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void release(@PathVariable UUID reservationId) {
        inventory.releaseOwned(CurrentUser.id(), reservationId);
    }
}
