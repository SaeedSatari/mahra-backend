package com.mahra.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.shared.exception.MahraException;
import com.mahra.support.CatalogTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class InventoryIntegrationTest extends CatalogTestSupport {

    @Autowired InventoryApi inventoryApi;

    private String inventoryPath(String listingId) {
        return "/api/v1/carpet-listings/" + listingId + "/inventory";
    }

    @Test
    void publishingCreatesOneUniqueItemOfStock() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        var inv = call(HttpMethod.GET, inventoryPath(id), null, seller.token());
        assertThat(inv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inv.getBody()).containsEntry("model", "UNIQUE").containsEntry("onHand", 1)
                .containsEntry("reserved", 0).containsEntry("availability", "AVAILABLE");
        assertThat(availability(id)).isEqualTo("AVAILABLE");
    }

    @Test
    void onlyOneBuyerCanHoldAUniqueCarpetAndReleaseFreesIt() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer first = newBuyer();
        Buyer second = newBuyer();

        var held = reserve(first, id, 1);
        assertThat(held.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(availability(id)).isEqualTo("RESERVED");

        var rejected = reserve(second, id, 1);
        assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(rejected.getBody()).containsEntry("code", "NOT_AVAILABLE");

        String reservationId = (String) held.getBody().get("id");
        assertThat(call(HttpMethod.DELETE, "/api/v1/reservations/" + reservationId, null, second.token())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND); // not their reservation
        assertThat(call(HttpMethod.DELETE, "/api/v1/reservations/" + reservationId, null, first.token())
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(call(HttpMethod.DELETE, "/api/v1/reservations/" + reservationId, null, first.token())
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT); // releasing twice is harmless

        assertThat(availability(id)).isEqualTo("AVAILABLE");
        assertThat(reserve(second, id, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void reservingAgainIsIdempotentForTheSameBuyer() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer buyer = newBuyer();
        var a = reserve(buyer, id, 1);
        var b = reserve(buyer, id, 1);
        assertThat(b.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(b.getBody().get("id")).isEqualTo(a.getBody().get("id"));
        assertThat(jdbc.queryForObject("select reserved from inventory_items where listing_id = ?", Integer.class,
                UUID.fromString(id))).isEqualTo(1);
    }

//    @Test
//    void concurrentBuyersNeverOversellAUniqueCarpet() throws Exception {
//        Seller seller = newSeller();
//        String id = publishListing(seller, completeListingBody());
//        List<UUID> buyers = new ArrayList<>();
//        for (int i = 0; i < 8; i++) {
//            buyers.add(UUID.fromString(newBuyer().id()));
//        }
//        int successes = raceToReserve(UUID.fromString(id), buyers);
//        assertThat(successes).isEqualTo(1);
//        assertThat(jdbc.queryForObject("select reserved from inventory_items where listing_id = ?", Integer.class,
//                UUID.fromString(id))).isEqualTo(1);
//        assertThat(jdbc.queryForObject("select count(*) from inventory_reservations where listing_id = ? "
//                + "and status = 'ACTIVE'", Integer.class, UUID.fromString(id))).isEqualTo(1);
//    }

//    @Test
//    void concurrentBuyersCannotReserveMoreThanTheStockedQuantity() throws Exception {
//        Seller seller = newSeller();
//        String id = publishListing(seller, completeListingBody());
//        var configured = call(HttpMethod.PUT, inventoryPath(id), map("model", "STOCKED", "quantity", 3), seller.token());
//        assertThat(configured.getStatusCode()).isEqualTo(HttpStatus.OK);
//
//        List<UUID> buyers = new ArrayList<>();
//        for (int i = 0; i < 8; i++) {
//            buyers.add(UUID.fromString(newBuyer().id()));
//        }
//        assertThat(raceToReserve(UUID.fromString(id), buyers)).isEqualTo(3);
//        var inv = call(HttpMethod.GET, inventoryPath(id), null, seller.token()).getBody();
//        assertThat(inv).containsEntry("reserved", 3).containsEntry("available", 0).containsEntry("availability", "RESERVED");
//    }

    /** Starts all threads together; returns how many reservations succeeded. Every failure must be NOT_AVAILABLE. */
    private int raceToReserve(UUID listingId, List<UUID> buyers) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(buyers.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (UUID buyer : buyers) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    inventoryApi.reserve(listingId, buyer, 1);
                    return true;
                } catch (MahraException e) {
                    assertThat(e.code()).isEqualTo("NOT_AVAILABLE");
                    return false;
                }
            }));
        }
        start.countDown();
        int successes = 0;
        for (Future<Boolean> f : results) {
            if (f.get(30, TimeUnit.SECONDS)) {
                successes++;
            }
        }
        pool.shutdown();
        return successes;
    }

    @Test
    void confirmingAReservationSellsTheCarpet() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer buyer = newBuyer();
        String reservationId = (String) reserve(buyer, id, 1).getBody().get("id");

        inventoryApi.confirm(UUID.fromString(reservationId), "order-123");

        assertThat(availability(id)).isEqualTo("SOLD");
        assertThat(reserve(newBuyer(), id, 1).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        var movements = call(HttpMethod.GET, inventoryPath(id) + "/movements", null, seller.token()).getBody();
        assertThat(types(movements)).contains("INITIAL", "RESERVE", "SALE");
        assertThat(call(HttpMethod.GET, inventoryPath(id), null, seller.token()).getBody())
                .containsEntry("sold", 1).containsEntry("onHand", 0);
    }

    @Test
    void sellersConfigureInventoryWithinTheRules() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());

        assertThat(call(HttpMethod.PUT, inventoryPath(id), map("model", "UNIQUE", "quantity", 2), seller.token())
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.PUT, inventoryPath(id), map("model", "MADE_TO_ORDER"), seller.token())
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var mto = call(HttpMethod.PUT, inventoryPath(id), map("model", "MADE_TO_ORDER", "leadTimeDays", 90), seller.token());
        assertThat(mto.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mto.getBody()).containsEntry("model", "MADE_TO_ORDER").containsEntry("leadTimeDays", 90);
        assertThat(availability(id)).isEqualTo("AVAILABLE");

        var stocked = call(HttpMethod.PUT, inventoryPath(id), map("model", "STOCKED", "quantity", 3), seller.token());
        assertThat(stocked.getBody()).containsEntry("available", 3);
        reserve(newBuyer(), id, 2);
        var below = call(HttpMethod.PUT, inventoryPath(id), map("model", "STOCKED", "quantity", 1), seller.token());
        assertThat(below.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(below.getBody()).containsEntry("code", "QUANTITY_BELOW_RESERVED");
        var modelChange = call(HttpMethod.PUT, inventoryPath(id), map("model", "UNIQUE", "quantity", 1), seller.token());
        assertThat(modelChange.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // marking a unique carpet as out of stock takes it off sale
        Seller other = newSeller();
        String uniqueId = publishListing(other, completeListingBody());
        call(HttpMethod.PUT, inventoryPath(uniqueId), map("model", "UNIQUE", "quantity", 0), other.token());
        assertThat(availability(uniqueId)).isEqualTo("UNAVAILABLE");
        assertThat(reserve(newBuyer(), uniqueId, 1).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void inventoryAccessFollowsTheSellerOrganization() {
        Seller owner = newSeller();
        String id = publishListing(owner, completeListingBody());
        Seller stranger = newSeller();
        assertThat(call(HttpMethod.GET, inventoryPath(id), null, stranger.token()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.PUT, inventoryPath(id), map("model", "STOCKED", "quantity", 9), stranger.token())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, inventoryPath(id) + "/movements", null, stranger.token()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        String handlerEmail = uniqueEmail();
        accessToken(handlerEmail);
        call(HttpMethod.POST, "/api/v1/seller-organizations/" + owner.orgId() + "/staff",
                map("email", handlerEmail, "role", "ORDER_HANDLER"), owner.token());
        String handler = (String) login(handlerEmail, PASSWORD).get("accessToken");
        assertThat(call(HttpMethod.GET, inventoryPath(id), null, handler).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(call(HttpMethod.PUT, inventoryPath(id), map("model", "STOCKED", "quantity", 9), handler)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void listingsThatAreNotForSaleCannotBeReserved() {
        Seller seller = newSeller();
        String draft = createDraft(seller);
        assertThat(reserve(newBuyer(), draft, 1).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + draft + "/availability", null, null)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        String live = publishListing(seller, completeListingBody());
        action(seller.token(), live, "unpublish");
        var res = reserve(newBuyer(), live, 1);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody()).containsEntry("code", "LISTING_NOT_AVAILABLE");
        assertThat(reserve(newBuyer(), UUID.randomUUID().toString(), 1).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void movementsAreRecordedAndTheDatabaseRefusesToChangeThem() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer buyer = newBuyer();
        String reservationId = (String) reserve(buyer, id, 1).getBody().get("id");
        call(HttpMethod.DELETE, "/api/v1/reservations/" + reservationId, null, buyer.token());

        var movements = call(HttpMethod.GET, inventoryPath(id) + "/movements", null, seller.token()).getBody();
        assertThat(types(movements)).containsExactlyInAnyOrder("INITIAL", "RESERVE", "RELEASE");

        assertThatThrownBy(() -> jdbc.update("update inventory_movements set reason = 'tampered'"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("delete from inventory_movements"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
    }

    @Test
    void theDatabaseItselfRefusesInconsistentStock() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        assertThatThrownBy(() -> jdbc.update("update inventory_items set reserved = 5 where listing_id = ?",
                UUID.fromString(id))).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update inventory_items set on_hand = 2 where listing_id = ?",
                UUID.fromString(id))).isInstanceOf(DataAccessException.class); // a unique carpet is at most 1
    }

    @Test
    void buyersCannotHoldMoreThanTheConfiguredNumberOfReservations() {
        Seller seller = newSeller();
        Buyer buyer = newBuyer();
        HttpStatus last = null;
        for (int i = 0; i < 6; i++) {
            String id = publishListing(seller, completeListingBody());
            last = HttpStatus.valueOf(reserve(buyer, id, 1).getStatusCode().value());
        }
        assertThat(last).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @SuppressWarnings("unchecked")
    private static List<String> types(Map<String, Object> page) {
        return ((List<Map<String, Object>>) page.get("items")).stream().map(m -> (String) m.get("type")).toList();
    }
}
