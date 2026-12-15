package com.prova.content;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads the original content from {@code resources/seed} on start-up (SPEC 7). Upserts by id, so editing
 * a JSON file and restarting updates the database; content is never deleted here because attempts
 * reference it.
 */
@Component
@Order(0)
@RequiredArgsConstructor
@Slf4j
public class ContentSeeder implements ApplicationRunner {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    record ReadingTextSeed(String id, int level, String title, String text, String reviewStatus) {
    }

    record QuestionSeed(String id, String role, int difficulty, String text, List<String> expectedPoints,
            int prepSeconds, String reviewStatus) {
    }

    record LessonSeed(String id, int position, String title, String kind, String instructions, String content,
            int maxSeconds, String reviewStatus) {
    }

    record UnitSeed(String id, int position, String title, String description, String focus, String reviewStatus,
            List<LessonSeed> lessons) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int texts = seedReadingTexts();
        int questions = seedQuestions();
        int lessons = seedUnits();
        log.info("Content seeded: {} reading texts, {} questions, {} lessons", texts, questions, lessons);
    }

    private int seedReadingTexts() {
        List<ReadingTextSeed> seeds = read("seed/reading-texts.json", new TypeReference<>() { });
        for (ReadingTextSeed s : seeds) {
            jdbc.sql("""
                    insert into reading_texts (id, level, title, text, word_count, review_status)
                    values (:id, :level, :title, :text, :wordCount, :status)
                    on conflict (id) do update set level = excluded.level, title = excluded.title,
                      text = excluded.text, word_count = excluded.word_count, review_status = excluded.review_status
                    """)
                    .param("id", s.id()).param("level", (short) s.level()).param("title", s.title())
                    .param("text", s.text()).param("wordCount", s.text().trim().split("\\s+").length)
                    .param("status", s.reviewStatus()).update();
        }
        return seeds.size();
    }

    private int seedQuestions() {
        if (!new ClassPathResource("seed/questions.json").exists()) {
            return 0;
        }
        List<QuestionSeed> seeds = read("seed/questions.json", new TypeReference<>() { });
        for (QuestionSeed s : seeds) {
            jdbc.sql("""
                    insert into questions (id, role, difficulty, text, expected_points, prep_seconds, review_status)
                    values (:id, :role, :difficulty, :text, cast(:points as jsonb), :prep, :status)
                    on conflict (id) do update set role = excluded.role, difficulty = excluded.difficulty,
                      text = excluded.text, expected_points = excluded.expected_points,
                      prep_seconds = excluded.prep_seconds, review_status = excluded.review_status
                    """)
                    .param("id", s.id()).param("role", s.role()).param("difficulty", (short) s.difficulty())
                    .param("text", s.text()).param("points", json.writeValueAsString(s.expectedPoints()))
                    .param("prep", s.prepSeconds()).param("status", s.reviewStatus()).update();
        }
        return seeds.size();
    }

    private int seedUnits() {
        if (!new ClassPathResource("seed/units.json").exists()) {
            return 0;
        }
        List<UnitSeed> units = read("seed/units.json", new TypeReference<>() { });
        int lessons = 0;
        for (UnitSeed u : units) {
            jdbc.sql("""
                    insert into units (id, position, title, description, focus, review_status)
                    values (:id, :position, :title, :description, :focus, :status)
                    on conflict (id) do update set position = excluded.position, title = excluded.title,
                      description = excluded.description, focus = excluded.focus,
                      review_status = excluded.review_status
                    """)
                    .param("id", u.id()).param("position", u.position()).param("title", u.title())
                    .param("description", u.description()).param("focus", u.focus())
                    .param("status", u.reviewStatus()).update();
            for (LessonSeed l : u.lessons()) {
                jdbc.sql("""
                        insert into lessons (id, unit_id, position, title, kind, instructions, content, max_seconds,
                          review_status)
                        values (:id, :unit, :position, :title, :kind, :instructions, :content, :maxSeconds, :status)
                        on conflict (id) do update set unit_id = excluded.unit_id, position = excluded.position,
                          title = excluded.title, kind = excluded.kind, instructions = excluded.instructions,
                          content = excluded.content, max_seconds = excluded.max_seconds,
                          review_status = excluded.review_status
                        """)
                        .param("id", l.id()).param("unit", u.id()).param("position", l.position())
                        .param("title", l.title()).param("kind", l.kind()).param("instructions", l.instructions())
                        .param("content", l.content()).param("maxSeconds", l.maxSeconds())
                        .param("status", l.reviewStatus()).update();
                lessons++;
            }
        }
        return lessons;
    }

    private <T> T read(String path, TypeReference<T> type) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return json.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }
}
