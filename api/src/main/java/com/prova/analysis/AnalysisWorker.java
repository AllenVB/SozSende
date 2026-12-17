package com.prova.analysis;

import com.prova.attempt.AttemptRepository;
import com.prova.audio.UnreadableAudioException;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Polls the queue; failed jobs are retried with growing delays, at most {@code maxTries} times. */
@Component
@RequiredArgsConstructor
@Slf4j
public class AnalysisWorker {

    private static final int MAX_JOBS_PER_TICK = 10;

    private final JobQueue queue;
    private final AnalysisPipeline pipeline;
    private final AnalysisProperties properties;
    private final AttemptRepository attempts;
    private final TransactionTemplate tx;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${prova.analysis.poll-interval:500ms}")
    public void tick() {
        if (properties.workerEnabled()) {
            drain();
        }
    }

    /** Processes due jobs until the queue is empty or the per-tick cap is reached. Returns jobs handled. */
    public int drain() {
        int handled = 0;
        while (handled < MAX_JOBS_PER_TICK) {
            Optional<JobQueue.Job> next = queue.claim(properties.lease());
            if (next.isEmpty()) {
                break;
            }
            runOne(next.get());
            handled++;
        }
        return handled;
    }

    private void runOne(JobQueue.Job job) {
        try {
            pipeline.process(job);
        } catch (Exception | Error e) {
            // An Error (out of memory on a pathological file) must not leave the job RUNNING, or the lease
            // expires and the same file is claimed again forever.
            log.warn("Analysis of attempt {} failed (try {}): {}", job.attemptId(), job.retryCount() + 1,
                    e.getClass().getSimpleName());
            String error = e.getClass().getSimpleName();
            boolean permanent = e instanceof UnreadableAudioException || e instanceof Error;
            String reason = permanent ? "AUDIO_UNREADABLE" : "ANALYSIS_FAILED";
            tx.executeWithoutResult(s -> {
                boolean retrying = queue.retryOrFail(job, permanent ? 1 : properties.maxTries(),
                        properties.backoffFor(job.retryCount()), error);
                if (!retrying) {
                    attempts.findById(job.attemptId()).ifPresent(a -> a.fail(reason, clock.instant()));
                }
            });
        }
    }
}
