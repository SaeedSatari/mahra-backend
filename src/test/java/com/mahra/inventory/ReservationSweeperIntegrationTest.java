package com.mahra.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.mahra.support.CatalogTestSupport;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"mahra.inventory.reservation-ttl=PT2S", "mahra.inventory.sweep-interval=PT1S"})
class ReservationSweeperIntegrationTest extends CatalogTestSupport {

    @Test
    void theSweeperReleasesExpiredHoldsInTheBackground() {
        Seller seller = newSeller();
        String id = publishListing(seller, completeListingBody());
        Buyer buyer = newBuyer();
        assertThat(reserve(buyer, id, 1).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(availability(id)).isEqualTo("RESERVED");

        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> assertThat(availability(id)).isEqualTo("AVAILABLE"));
        assertThat(jdbc.queryForObject("select count(*) from inventory_reservations where listing_id = ? "
                + "and status = 'EXPIRED'", Integer.class, java.util.UUID.fromString(id))).isEqualTo(1);
    }
}
