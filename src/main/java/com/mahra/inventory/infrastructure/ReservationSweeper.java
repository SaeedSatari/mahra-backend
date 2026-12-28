package com.mahra.inventory.infrastructure;

import com.mahra.inventory.application.InventoryService;
import com.mahra.shared.infrastructure.MahraProperties;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Frees stock held by expired reservations. Each reservation is settled in its own transaction under the item
 * lock, so several application instances can run this safely. (Reservations are also expired lazily whenever
 * someone tries to reserve the same item, so buyers never wait for the sweeper.)
 */
@Configuration
@EnableScheduling
class ReservationSweeper {
    private static final Logger log = LoggerFactory.getLogger(ReservationSweeper.class);

    private final InventoryService inventory;
    private final MahraProperties props;

    ReservationSweeper(InventoryService inventory, MahraProperties props) {
        this.inventory = inventory;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${mahra.inventory.sweep-interval}", initialDelayString = "${mahra.inventory.sweep-interval}")
    void sweep() {
        List<UUID> due = inventory.findDueReservationIds(props.inventory().sweepBatchSize());
        for (UUID id : due) {
            try {
                inventory.expireOne(id);
            } catch (RuntimeException e) {
                log.warn("Could not expire reservation {}: {}", id, e.getClass().getSimpleName());
            }
        }
        if (!due.isEmpty()) {
            log.info("Processed {} due reservation(s)", due.size());
        }
    }
}
