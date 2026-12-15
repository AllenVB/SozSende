package com.prova.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class JobQueueIT {

    static final Duration LEASE = Duration.ofMinutes(5);

    @Autowired
    JobQueue queue;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    AnalysisWorker worker;

    UUID attemptId;

    @BeforeEach
    void setUp() {
        // Leave the queue empty so claims below only see this test's job.
        worker.drain();
        UUID userId = UUID.randomUUID();
        attemptId = UUID.randomUUID();
        jdbc.sql("insert into users (id, is_guest) values (:id, true)").param("id", userId).update();
        jdbc.sql("""
                insert into attempts (id, user_id, type, reading_text_id, status, idempotency_key)
                values (:id, :user, 'READING', 'rt-1-01', 'UPLOADED', :key)
                """).param("id", attemptId).param("user", userId).param("key", attemptId.toString()).update();
    }

    String status() {
        return jdbc.sql("select status from analysis_jobs where attempt_id = :id").param("id", attemptId)
                .query(String.class).single();
    }

    @Test
    void shouldEnqueueOnlyOncePerAttempt() {
        assertThat(queue.enqueue(attemptId)).isTrue();
        assertThat(queue.enqueue(attemptId)).isFalse();
    }

    @Test
    void shouldNotHandOutClaimedJobTwice() {
        queue.enqueue(attemptId);

        assertThat(queue.claim(LEASE)).isPresent();
        assertThat(queue.claim(LEASE)).isEmpty();
    }

    @Test
    void shouldDelayRetryByBackoff() {
        queue.enqueue(attemptId);
        JobQueue.Job job = queue.claim(LEASE).orElseThrow();

        boolean retrying = queue.retryOrFail(job, 3, Duration.ofMinutes(10), "IOException");

        assertThat(retrying).isTrue();
        assertThat(status()).isEqualTo("QUEUED");
        assertThat(queue.claim(LEASE)).isEmpty();
    }

    @Test
    void shouldFailJobAfterMaxTries() {
        queue.enqueue(attemptId);
        JobQueue.Job job = queue.claim(LEASE).orElseThrow();
        queue.retryOrFail(job, 3, Duration.ZERO, "IOException");
        job = queue.claim(LEASE).orElseThrow();
        assertThat(job.retryCount()).isEqualTo(1);
        queue.retryOrFail(job, 3, Duration.ZERO, "IOException");
        job = queue.claim(LEASE).orElseThrow();

        boolean retrying = queue.retryOrFail(job, 3, Duration.ZERO, "IOException");

        assertThat(retrying).isFalse();
        assertThat(status()).isEqualTo("FAILED");
        assertThat(queue.claim(LEASE)).isEmpty();
    }

    @Test
    void shouldReclaimJobWhoseWorkerDied() {
        queue.enqueue(attemptId);
        queue.claim(LEASE).orElseThrow();
        jdbc.sql("update analysis_jobs set locked_at = now() - interval '10 minutes' where attempt_id = :id")
                .param("id", attemptId).update();

        assertThat(queue.claim(LEASE)).isPresent();
    }

    @Test
    void shouldGrowBackoffFourfold() {
        AnalysisProperties p = new AnalysisProperties(true, 3, Duration.ofSeconds(10), LEASE, "x");

        assertThat(p.backoffFor(0)).isEqualTo(Duration.ofSeconds(10));
        assertThat(p.backoffFor(1)).isEqualTo(Duration.ofSeconds(40));
        assertThat(p.backoffFor(2)).isEqualTo(Duration.ofSeconds(160));
    }
}
