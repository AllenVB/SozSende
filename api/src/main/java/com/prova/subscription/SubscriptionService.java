package com.prova.subscription;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    static final String ACTIVE = "ACTIVE";
    static final String EXPIRED = "EXPIRED";

    private final EntitlementSource source;
    private final SubscriptionProperties properties;
    private final JdbcClient jdbc;
    private final Clock clock;

    public record SubscriptionView(boolean premium, String productId, Instant expiresAt, int freeDailyAnalyses) {
    }

    private record Row(String plan, String status, Instant expiresAt) {
    }

    @Transactional(readOnly = true)
    public SubscriptionView view(UUID userId) {
        Optional<Row> row = row(userId);
        boolean premium = row.map(this::active).orElse(false);
        return new SubscriptionView(premium, row.map(Row::plan).filter(p -> !p.isBlank()).orElse(null),
                row.map(Row::expiresAt).orElse(null), properties.freeDailyAnalyses());
    }

    @Transactional(readOnly = true)
    public boolean isPremium(UUID userId) {
        return row(userId).map(this::active).orElse(false);
    }

    /** Asks the store and stores the answer; called after a purchase or restore and from the webhook. */
    @Transactional
    public SubscriptionView sync(UUID userId) {
        StoreEntitlement e = source.fetch(userId);
        jdbc.sql("""
                insert into subscriptions (user_id, plan, status, expires_at, updated_at)
                values (:user, :plan, :status, :expires, :now)
                on conflict (user_id) do update set plan = excluded.plan, status = excluded.status,
                  expires_at = excluded.expires_at, updated_at = excluded.updated_at
                """)
                .param("user", userId)
                .param("plan", e.productId() == null ? "" : e.productId())
                .param("status", e.active() ? ACTIVE : EXPIRED)
                .param("expires", e.expiresAt() == null ? null : Timestamp.from(e.expiresAt()), java.sql.Types.TIMESTAMP)
                .param("now", Timestamp.from(clock.instant()))
                .update();
        return view(userId);
    }

    /**
     * RevenueCat webhook: the payload only says whose status changed; the state itself is re-read from the
     * store, so a forged or replayed event cannot grant anything. Unknown ids are ignored.
     */
    @Transactional
    public int handleWebhook(JsonNode body) {
        JsonNode event = body.path("event");
        Set<UUID> ids = new LinkedHashSet<>();
        addId(ids, event.path("app_user_id"));
        addId(ids, event.path("original_app_user_id"));
        for (String field : new String[] {"transferred_from", "transferred_to", "aliases"}) {
            event.path(field).forEach(n -> addId(ids, n));
        }
        int synced = 0;
        for (UUID id : ids) {
            if (userExists(id)) {
                sync(id);
                synced++;
            }
        }
        return synced;
    }

    private boolean active(Row r) {
        return ACTIVE.equals(r.status()) && (r.expiresAt() == null || r.expiresAt().isAfter(clock.instant()));
    }

    private Optional<Row> row(UUID userId) {
        return jdbc.sql("select plan, status, expires_at from subscriptions where user_id = :user")
                .param("user", userId)
                .query((rs, n) -> new Row(rs.getString("plan"), rs.getString("status"),
                        rs.getTimestamp("expires_at") == null ? null : rs.getTimestamp("expires_at").toInstant()))
                .optional();
    }

    private boolean userExists(UUID id) {
        return jdbc.sql("select exists(select 1 from users where id = :id and deleted_at is null)")
                .param("id", id).query(Boolean.class).single();
    }

    private static void addId(Set<UUID> ids, JsonNode node) {
        if (!node.isString()) {
            return;
        }
        try {
            ids.add(UUID.fromString(node.asString()));
        } catch (IllegalArgumentException e) {
            // RevenueCat anonymous ids ($RCAnonymousID:...) are not users of this service.
        }
    }
}
