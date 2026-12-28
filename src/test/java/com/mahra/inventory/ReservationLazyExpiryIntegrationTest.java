package com.mahra.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.mahra.support.CatalogTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;

/** The background sweeper is effectively disabled here, so expiry must happen when the next buyer arrives. */
@TestPropertySource(properties = {"mahra.inventory.reservation-ttl=PT2S", "mahra.inventory.sweep-interval=PT1H"})
class ReservationLazyExpiryIntegrationTest extends CatalogTestSupport {

    @Test
    void anExpiredHoldNeverBlocksTheNextBuyer() throws Exception {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer first = newBuyer();
        Buyer second = newBuyer();

        assertThat(reserve(first, id, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(reserve(second, id, 1).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        Thread.sleep(3000);

        assertThat(reserve(second, id, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(jdbc.queryForObject("select count(*) from inventory_reservations where listing_id = ? "
                + "and status = 'EXPIRED'", Integer.class, java.util.UUID.fromString(id))).isEqualTo(1);
        assertThat(call(HttpMethod.GET, "/api/v1/carpet-listings/" + id + "/inventory/movements", null, seller.token())
                .getBody().toString()).contains("EXPIRE");
    }
}
