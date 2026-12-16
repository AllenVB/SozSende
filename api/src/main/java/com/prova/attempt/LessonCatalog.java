package com.prova.attempt;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Minimal lesson lookups needed to validate lesson attempts. */
@Component
@RequiredArgsConstructor
public class LessonCatalog {

    private final JdbcClient jdbc;

    /** What the analysis needs to know about a lesson. {@code content} is a text or a spoken prompt. */
    public record LessonInfo(String id, LessonKind kind, String content) {
    }

    public enum LessonKind {
        /** Hold one vowel ("aaa"); scored from the signal only. */
        SUSTAINED_VOICE,
        /** Read {@code content} aloud; scored like a reading. */
        READ_TEXT,
        /** Talk about the topic in {@code content}; delivery only, no content evaluation. */
        FREE_SPEECH,
        /** Answer the interview question in {@code content}; delivery and content. */
        ANSWER
    }

    public Optional<LessonInfo> find(String lessonId) {
        return jdbc.sql("select id, kind, content from lessons where id = :id").param("id", lessonId)
                .query((rs, i) -> new LessonInfo(rs.getString(1), LessonKind.valueOf(rs.getString(2)),
                        rs.getString(3)))
                .optional();
    }

    /** Lessons open one after another inside each unit; the first lesson of every unit is open. */
    public boolean isOpen(UUID userId, String lessonId) {
        return jdbc.sql("""
                select l.position = 1 or exists (
                  select 1 from lessons prev join lesson_progress p on p.lesson_id = prev.id
                  where prev.unit_id = l.unit_id and prev.position = l.position - 1
                    and p.user_id = :user and p.completed_at is not null)
                from lessons l where l.id = :id
                """).param("id", lessonId).param("user", userId).query(Boolean.class).optional().orElse(false);
    }

    public boolean exists(String lessonId) {
        return jdbc.sql("select count(*) from lessons where id = :id").param("id", lessonId).query(Long.class)
                .single() > 0;
    }

    public int maxDurationMs(String lessonId) {
        return jdbc.sql("select max_seconds from lessons where id = :id").param("id", lessonId).query(Integer.class)
                .optional().orElse(90) * 1000;
    }
}
