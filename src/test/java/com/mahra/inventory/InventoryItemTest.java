package com.mahra.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.inventory.domain.InventoryItem;
import com.mahra.inventory.domain.InventoryModel;
import com.mahra.inventory.domain.Reservation;
import com.mahra.inventory.domain.ReservationStatus;
import com.mahra.shared.exception.MahraException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InventoryItemTest {
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final UUID LISTING = UUID.randomUUID();

    private static InventoryItem unique() {
        return InventoryItem.create(LISTING, InventoryModel.UNIQUE, 1, null, NOW);
    }

    private static InventoryItem stocked(int qty) {
        return InventoryItem.create(LISTING, InventoryModel.STOCKED, qty, null, NOW);
    }

    @Test
    void aUniqueCarpetCanBeHeldByOnlyOneBuyer() {
        InventoryItem item = unique();
        item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        assertThat(item.availability()).isEqualTo(Availability.RESERVED);
        assertThatThrownBy(() -> item.reserve(UUID.randomUUID(), 1, TTL, NOW))
                .isInstanceOf(MahraException.class).extracting("code").isEqualTo("NOT_AVAILABLE");
    }

    @Test
    void aUniqueCarpetHasQuantityZeroOrOne() {
        assertThatThrownBy(() -> InventoryItem.create(LISTING, InventoryModel.UNIQUE, 2, null, NOW))
                .isInstanceOf(MahraException.class);
        assertThat(InventoryItem.create(LISTING, InventoryModel.UNIQUE, 0, null, NOW).availability())
                .isEqualTo(Availability.UNAVAILABLE);
    }

    @Test
    void confirmingASaleMakesItSoldAndFinal() {
        InventoryItem item = unique();
        Reservation r = item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        item.confirmSale(r, "order-1", NOW.plusSeconds(60));
        assertThat(item.availability()).isEqualTo(Availability.SOLD);
        assertThat(item.onHand()).isZero();
        assertThat(item.sold()).isEqualTo(1);
        assertThat(item.reserved()).isZero();
        assertThatThrownBy(() -> item.reserve(UUID.randomUUID(), 1, TTL, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> item.confirmSale(r, "again", NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void releasingMakesTheCarpetAvailableAgain() {
        InventoryItem item = unique();
        Reservation r = item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        item.giveBack(r, ReservationStatus.RELEASED, NOW);
        assertThat(item.availability()).isEqualTo(Availability.AVAILABLE);
        assertThat(r.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThatThrownBy(() -> item.giveBack(r, ReservationStatus.RELEASED, NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void expiredReservationsCannotBeConfirmed() {
        InventoryItem item = unique();
        Reservation r = item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        assertThatThrownBy(() -> item.confirmSale(r, "late", NOW.plus(TTL).plusSeconds(1)))
                .isInstanceOf(MahraException.class).extracting("code").isEqualTo("RESERVATION_EXPIRED");
    }

    @Test
    void stockedItemsAllowReservationsUpToTheQuantity() {
        InventoryItem item = stocked(3);
        Reservation first = item.reserve(UUID.randomUUID(), 2, TTL, NOW);
        item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        assertThat(item.availability()).isEqualTo(Availability.RESERVED);
        assertThatThrownBy(() -> item.reserve(UUID.randomUUID(), 1, TTL, NOW)).isInstanceOf(MahraException.class);
        item.giveBack(first, ReservationStatus.EXPIRED, NOW);
        assertThat(item.available()).isEqualTo(2);
        assertThatThrownBy(() -> item.reserve(UUID.randomUUID(), 3, TTL, NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void stockedItemsSellOutAndShowAsSold() {
        InventoryItem item = stocked(1);
        Reservation r = item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        item.confirmSale(r, "o", NOW);
        assertThat(item.availability()).isEqualTo(Availability.SOLD);
    }

    @Test
    void madeToOrderItemsAreNotLimitedByStockButNeedALeadTime() {
        InventoryItem item = InventoryItem.create(LISTING, InventoryModel.MADE_TO_ORDER, null, 60, NOW);
        for (int i = 0; i < 5; i++) {
            item.reserve(UUID.randomUUID(), 2, TTL, NOW);
        }
        assertThat(item.availability()).isEqualTo(Availability.AVAILABLE);
        assertThat(item.onHand()).isNull();
        assertThatThrownBy(() -> InventoryItem.create(LISTING, InventoryModel.MADE_TO_ORDER, null, null, NOW))
                .isInstanceOf(MahraException.class);
    }

    @Test
    void quantityCannotDropBelowWhatBuyersHold() {
        InventoryItem item = stocked(5);
        item.reserve(UUID.randomUUID(), 3, TTL, NOW);
        assertThatThrownBy(() -> item.configure(InventoryModel.STOCKED, 2, null, NOW))
                .isInstanceOf(MahraException.class).extracting("code").isEqualTo("QUANTITY_BELOW_RESERVED");
        item.configure(InventoryModel.STOCKED, 3, null, NOW);
        assertThat(item.available()).isZero();
    }

    @Test
    void theModelCannotChangeWhileReservationsExist() {
        InventoryItem item = stocked(5);
        item.reserve(UUID.randomUUID(), 1, TTL, NOW);
        assertThatThrownBy(() -> item.configure(InventoryModel.UNIQUE, 1, null, NOW))
                .isInstanceOf(MahraException.class).extracting("code").isEqualTo("INVENTORY_HAS_RESERVATIONS");
    }

    @Test
    void reservationsMustHaveAPositiveQuantity() {
        assertThatThrownBy(() -> stocked(5).reserve(UUID.randomUUID(), 0, TTL, NOW)).isInstanceOf(MahraException.class);
        assertThatThrownBy(() -> unique().reserve(UUID.randomUUID(), 2, TTL, NOW)).isInstanceOf(MahraException.class);
    }
}
