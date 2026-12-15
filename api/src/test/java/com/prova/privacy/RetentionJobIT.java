package com.prova.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.IntegrationTest;
import com.prova.support.InMemoryObjectStorage;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class RetentionJobIT {

    @Autowired
    RetentionJob job;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    InMemoryObjectStorage storage;

    UUID attemptWithAudio(UUID userId, Duration age) {
        UUID id = UUID.randomUUID();
        String key = "u/" + userId + "/a/" + id + ".m4a";
        jdbc.sql("""
                insert into attempts (id, user_id, type, reading_text_id, status, audio_key, idempotency_key, created_at)
                values (:id, :user, 'READING', 'rt-1-01', 'COMPLETED', :key, :idem, :created)
                """).param("id", id).param("user", userId).param("key", key).param("idem", id.toString())
                .param("created", Timestamp.from(Instant.now().minus(age))).update();
        storage.put(key, new byte[] {1, 2, 3});
        return id;
    }

    String audioKey(UUID attemptId) {
        return jdbc.sql("select audio_key from attempts where id = :id").param("id", attemptId)
                .query(String.class).optional().orElse(null);
    }

    @Test
    void shouldDeleteRecordingsOlderThanThirtyDaysAndKeepNewerOnes() {
        UUID userId = UUID.randomUUID();
        jdbc.sql("insert into users (id, is_guest) values (:id, true)").param("id", userId).update();
        UUID old = attemptWithAudio(userId, Duration.ofDays(31));
        UUID recent = attemptWithAudio(userId, Duration.ofDays(29));
        String oldKey = audioKey(old);

        job.run();

        assertThat(audioKey(old)).isNull();
        assertThat(storage.contains(oldKey)).isFalse();
        assertThat(audioKey(recent)).isNotNull();
        assertThat(storage.contains(audioKey(recent))).isTrue();
    }
}
