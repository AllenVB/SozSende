package com.prova.privacy;

import com.prova.attempt.Attempt;
import com.prova.attempt.AttemptRepository;
import com.prova.storage.ObjectStorage;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Raw recordings are deleted after 30 days by default; scores and transcripts stay (SPEC 8). */
@Service
@RequiredArgsConstructor
@Slf4j
public class RetentionJob {

    private static final int BATCH = 500;

    private final AttemptRepository attempts;
    private final ObjectStorage storage;
    private final RetentionProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    @ConfigurationProperties(prefix = "prova.retention")
    public record RetentionProperties(@DefaultValue("30") int audioDays) {
    }

    @Scheduled(cron = "${prova.retention.cron:0 17 3 * * *}", zone = "Europe/Istanbul")
    public void run() {
        int total = 0;
        int deleted;
        do {
            Integer batch = tx.execute(s -> purgeBatch());
            deleted = batch == null ? 0 : batch;
            total += deleted;
        } while (deleted == BATCH);
        if (total > 0) {
            log.info("Retention: deleted {} recordings older than {} days", total, properties.audioDays());
        }
    }

    /** One batch; must run inside a transaction so that {@code forgetAudio} is saved. */
    int purgeBatch() {
        List<Attempt> old = attempts.findWithAudioOlderThan(
                clock.instant().minus(Duration.ofDays(properties.audioDays())),
                Limit.of(BATCH));
        for (Attempt a : old) {
            storage.delete(a.getAudioKey());
            a.forgetAudio();
        }
        return old.size();
    }
}
