package com.prova.analysis;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** PostgreSQL job queue using {@code FOR UPDATE SKIP LOCKED} (SPEC 2). */
@Repository
@RequiredArgsConstructor
public class JobQueue {

    public static final String QUEUED = "QUEUED";
    public static final String RUNNING = "RUNNING";
    public static final String DONE = "DONE";
    public static final String FAILED = "FAILED";

    private final JdbcClient jdbc;
    private final Clock clock;

    public record Job(UUID id, UUID attemptId, int retryCount) {
    }

    /** Enqueues once per attempt; a second call is a no-op, which makes submit idempotent. */
    public boolean enqueue(UUID attemptId) {
        return jdbc.sql("""
                insert into analysis_jobs (id, attempt_id, status, retry_count, next_run_at, stage)
                values (:id, :attempt, 'QUEUED', 0, :now, 'QUEUED')
                on conflict (attempt_id) do nothing
                """)
                .param("id", UUID.randomUUID()).param("attempt", attemptId)
                .param("now", java.sql.Timestamp.from(clock.instant())).update() == 1;
    }

    /**
     * Claims the next due job. A job stuck in RUNNING longer than {@code lease} (crashed worker) is
     * claimed again.
     */
    @Transactional
    public Optional<Job> claim(Duration lease) {
        Instant now = clock.instant();
        return jdbc.sql("""
                update analysis_jobs set status = 'RUNNING', locked_at = :now
                where id = (
                  select id from analysis_jobs
                  where (status = 'QUEUED' and next_run_at <= :now)
                     or (status = 'RUNNING' and locked_at < :staleBefore)
                  order by next_run_at
                  for update skip locked
                  limit 1)
                returning id, attempt_id, retry_count
                """)
                .param("now", java.sql.Timestamp.from(now))
                .param("staleBefore", java.sql.Timestamp.from(now.minus(lease)))
                .query((rs, i) -> new Job(rs.getObject("id", UUID.class), rs.getObject("attempt_id", UUID.class),
                        rs.getInt("retry_count")))
                .optional();
    }

    public void stage(UUID jobId, String stage) {
        jdbc.sql("update analysis_jobs set stage = :stage where id = :id").param("stage", stage).param("id", jobId)
                .update();
    }

    public void done(UUID jobId) {
        jdbc.sql("update analysis_jobs set status = 'DONE', stage = 'DONE', locked_at = null where id = :id")
                .param("id", jobId).update();
    }

    /** Schedules a retry; returns false when the job has used up its attempts and is now FAILED. */
    public boolean retryOrFail(Job job, int maxTries, Duration backoff, String error) {
        int tries = job.retryCount() + 1;
        String safeError = error == null ? null : error.substring(0, Math.min(error.length(), 300));
        if (tries >= maxTries) {
            jdbc.sql("""
                    update analysis_jobs set status = 'FAILED', retry_count = :tries, locked_at = null,
                      last_error = :error where id = :id
                    """).param("tries", tries).param("error", safeError).param("id", job.id()).update();
            return false;
        }
        jdbc.sql("""
                update analysis_jobs set status = 'QUEUED', retry_count = :tries, locked_at = null,
                  next_run_at = :next, last_error = :error, stage = 'QUEUED' where id = :id
                """)
                .param("tries", tries).param("next", java.sql.Timestamp.from(clock.instant().plus(backoff)))
                .param("error", safeError).param("id", job.id()).update();
        return true;
    }

    public Optional<String> stageOf(UUID attemptId) {
        return jdbc.sql("select stage from analysis_jobs where attempt_id = :id").param("id", attemptId)
                .query(String.class).optional();
    }
}
