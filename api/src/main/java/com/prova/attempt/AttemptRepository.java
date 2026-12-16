package com.prova.attempt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttemptRepository extends JpaRepository<Attempt, UUID> {

    Optional<Attempt> findByIdAndUserId(UUID id, UUID userId);

    Optional<Attempt> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    long countByUserIdAndStatusInAndSubmittedAtGreaterThanEqual(UUID userId, Collection<AttemptStatus> statuses,
            Instant from);

    long countByUserIdAndStatusIn(UUID userId, Collection<AttemptStatus> statuses);

    Optional<Attempt> findFirstByUserIdAndQuestionIdAndStatusOrderByCreatedAtAscIdAsc(UUID userId, String questionId,
            AttemptStatus status);

    Optional<Attempt> findFirstByUserIdAndQuestionIdAndStatusOrderByCreatedAtDescIdDesc(UUID userId, String questionId,
            AttemptStatus status);

    long countByUserIdAndQuestionIdAndStatus(UUID userId, String questionId, AttemptStatus status);

    @Query("""
            select a from Attempt a where a.userId = ?1
              and (a.createdAt < ?2 or (a.createdAt = ?2 and a.id < ?3))
            order by a.createdAt desc, a.id desc
            """)
    List<Attempt> pageBefore(UUID userId, Instant createdAt, UUID id, Limit limit);

    @Query("select a from Attempt a where a.userId = ?1 order by a.createdAt desc, a.id desc")
    List<Attempt> firstPage(UUID userId, Limit limit);

    List<Attempt> findByUserId(UUID userId);

    @Query(value = "select camera_metrics::text from attempts where id = ?1", nativeQuery = true)
    String cameraMetricsJson(UUID attemptId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "update attempts set camera_metrics = cast(?2 as jsonb) where id = ?1", nativeQuery = true)
    int storeCameraMetrics(UUID attemptId, String json);

    @Query("select a from Attempt a where a.audioKey is not null and a.createdAt < ?1")
    List<Attempt> findWithAudioOlderThan(Instant cutoff, Limit limit);
}
