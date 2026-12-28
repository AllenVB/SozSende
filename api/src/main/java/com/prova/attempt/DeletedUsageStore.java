package com.prova.attempt;

import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Daily counts of analyses whose attempts were deleted, so that deleting does not refill the quota. */
@Component
@RequiredArgsConstructor
class DeletedUsageStore {

    private final JdbcClient jdbc;

    record Usage(long analyses, long freeFollowUps) {
    }

    void add(UUID userId, LocalDate day, boolean freeFollowUp) {
        jdbc.sql("""
                insert into deleted_usage (user_id, day, analyses, free_follow_ups) values (:user, :day, 1, :free)
                on conflict (user_id, day) do update set analyses = deleted_usage.analyses + 1,
                  free_follow_ups = deleted_usage.free_follow_ups + excluded.free_follow_ups
                """).param("user", userId).param("day", day).param("free", freeFollowUp ? 1 : 0).update();
    }

    Usage on(UUID userId, LocalDate day) {
        return jdbc.sql("select analyses, free_follow_ups from deleted_usage where user_id = :user and day = :day")
                .param("user", userId).param("day", day)
                .query((rs, n) -> new Usage(rs.getLong(1), rs.getLong(2))).optional().orElse(new Usage(0, 0));
    }

    long total(UUID userId) {
        return jdbc.sql("select coalesce(sum(analyses), 0) from deleted_usage where user_id = :user")
                .param("user", userId).query(Long.class).single();
    }
}
