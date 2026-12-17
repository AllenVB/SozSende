package com.prova.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.prova.attempt.AttemptRepository;
import com.prova.audio.UnreadableAudioException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class AnalysisWorkerTest {

    final JobQueue queue = mock(JobQueue.class);
    final AnalysisPipeline pipeline = mock(AnalysisPipeline.class);
    final AttemptRepository attempts = mock(AttemptRepository.class);
    final TransactionTemplate tx = mock(TransactionTemplate.class);
    final AnalysisProperties properties = new AnalysisProperties(true, 3, Duration.ofSeconds(10),
            Duration.ofMinutes(5), "classpath:scoring/scoring-v1.json");
    final JobQueue.Job job = new JobQueue.Job(UUID.randomUUID(), UUID.randomUUID(), 0);
    AnalysisWorker worker;

    @BeforeEach
    void setUp() {
        worker = new AnalysisWorker(queue, pipeline, properties, attempts, tx, Clock.systemUTC());
        when(queue.claim(any())).thenReturn(Optional.of(job)).thenReturn(Optional.empty());
        doAnswer(inv -> {
            inv.<Consumer<TransactionStatus>>getArgument(0).accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
    }

    @Test
    void shouldRetryWithBackoffWhenAnalysisThrowsAnException() throws Exception {
        org.mockito.Mockito.doThrow(new IllegalStateException("boom")).when(pipeline).process(job);

        worker.drain();

        verify(queue).retryOrFail(eq(job), eq(3), any(), eq("IllegalStateException"));
    }

    @Test
    void shouldFailAtOnceWhenAudioCannotBeRead() throws Exception {
        org.mockito.Mockito.doThrow(new UnreadableAudioException("bad")).when(pipeline).process(job);

        worker.drain();

        verify(queue).retryOrFail(eq(job), eq(1), any(), eq("UnreadableAudioException"));
    }

    @Test
    void shouldFailAtOnceWithoutRetryWhenTheJvmReportsAnError() throws Exception {
        org.mockito.Mockito.doThrow(new OutOfMemoryError("heap")).when(pipeline).process(job);

        int handled = worker.drain();

        assertThat(handled).isEqualTo(1);
        verify(queue).retryOrFail(eq(job), eq(1), any(), eq("OutOfMemoryError"));
        verify(queue, org.mockito.Mockito.never()).retryOrFail(any(), anyInt(), any(), eq("IllegalStateException"));
    }
}
