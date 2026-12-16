package com.prova.subscription;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class RevenueCatEntitlementSourceTest {

    static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    final JsonMapper json = JsonMapper.builder().build();

    JsonNode subscriber(String entitlements) {
        return json.readTree("{\"subscriber\":{\"entitlements\":" + entitlements + "}}");
    }

    @Test
    void shouldBeActiveWhenEntitlementEndsInFuture() {
        StoreEntitlement e = RevenueCatEntitlementSource.parse(subscriber("""
                {"premium":{"expires_date":"2027-01-16T10:00:00Z","grace_period_expires_date":null,
                 "product_identifier":"prova_monthly","purchase_date":"2026-12-16T09:00:00Z"}}
                """), "premium", NOW);

        assertThat(e).isEqualTo(new StoreEntitlement(true, "prova_monthly", Instant.parse("2027-01-16T10:00:00Z")));
    }

    @Test
    void shouldBeInactiveWhenEntitlementExpired() {
        StoreEntitlement e = RevenueCatEntitlementSource.parse(subscriber("""
                {"premium":{"expires_date":"2026-12-01T00:00:00Z","product_identifier":"prova_monthly"}}
                """), "premium", NOW);

        assertThat(e.active()).isFalse();
        assertThat(e.expiresAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void shouldStayActiveDuringBillingGracePeriod() {
        StoreEntitlement e = RevenueCatEntitlementSource.parse(subscriber("""
                {"premium":{"expires_date":"2026-12-15T00:00:00Z","grace_period_expires_date":"2026-12-20T00:00:00Z",
                 "product_identifier":"prova_monthly"}}
                """), "premium", NOW);

        assertThat(e.active()).isTrue();
        assertThat(e.expiresAt()).isEqualTo(Instant.parse("2026-12-20T00:00:00Z"));
    }

    @Test
    void shouldTreatMissingEndAsLifetime() {
        StoreEntitlement e = RevenueCatEntitlementSource.parse(subscriber("""
                {"premium":{"expires_date":null,"product_identifier":"prova_lifetime"}}
                """), "premium", NOW);

        assertThat(e).isEqualTo(new StoreEntitlement(true, "prova_lifetime", null));
    }

    @Test
    void shouldBeInactiveWithoutTheEntitlement() {
        assertThat(RevenueCatEntitlementSource.parse(subscriber("{\"other\":{\"expires_date\":null}}"), "premium", NOW))
                .isEqualTo(StoreEntitlement.none());
        assertThat(RevenueCatEntitlementSource.parse(json.readTree("{}"), "premium", NOW))
                .isEqualTo(StoreEntitlement.none());
    }
}
