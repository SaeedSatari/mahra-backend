package com.mahra.shared.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahra.shared.security.ClientIp;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Append-only audit trail. Each entry commits in its own transaction so that failed or rolled-back
 * operations (e.g. a rejected login) are still recorded. Never put secrets or full tokens in details.
 */
@Component
public class AuditLog {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;

    AuditLog(JdbcTemplate jdbc, ObjectMapper mapper, PlatformTransactionManager tm) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.tx = new TransactionTemplate(tm);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void record(UUID actorId, String action, String resourceType, String resourceId,
                       Map<String, Object> details) {
        String json = null;
        if (details != null) {
            try {
                json = mapper.writeValueAsString(details);
            } catch (JsonProcessingException e) {
                json = "{}";
            }
        }
        final String detailsJson = json;
        tx.executeWithoutResult(status -> jdbc.update(
                "insert into audit_log (actor_id, action, resource_type, resource_id, ip_address, details) "
                        + "values (?, ?, ?, ?, cast(? as inet), cast(? as jsonb))",
                actorId, action, resourceType, resourceId, ClientIp.current(), detailsJson));
    }
}
