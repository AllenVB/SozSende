package com.prova.attempt;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Minimal lesson lookups needed to validate lesson attempts. */
@Component
@RequiredArgsConstructor
public class LessonCatalog {

    private final JdbcClient jdbc;

    public boolean exists(String lessonId) {
        return jdbc.sql("select count(*) from lessons where id = :id").param("id", lessonId).query(Long.class)
                .single() > 0;
    }

    public int maxDurationMs(String lessonId) {
        return jdbc.sql("select max_seconds from lessons where id = :id").param("id", lessonId).query(Integer.class)
                .optional().orElse(90) * 1000;
    }
}
