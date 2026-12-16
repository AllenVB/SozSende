package com.prova.progress;

import static org.assertj.core.api.Assertions.assertThat;

import com.prova.progress.LessonRecommender.LessonState;
import com.prova.progress.LessonRecommender.Reason;
import com.prova.progress.LessonRecommender.Status;
import com.prova.scoring.Criterion;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LessonRecommenderTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    static final String[] FOCUS = {"VOICE", "CLARITY", "TEMPO", "ACCURACY", "FLUENCY", "CONTENT"};

    /** Six units of five; the first lesson of each unit open, the rest locked. */
    static List<LessonState> freshPath() {
        List<LessonState> list = new ArrayList<>();
        for (int u = 1; u <= 6; u++) {
            for (int l = 1; l <= 5; l++) {
                list.add(new LessonState("u" + u + "-l" + l, "u" + u, u, l, FOCUS[u - 1],
                        l == 1 ? Status.OPEN : Status.LOCKED, null, null));
            }
        }
        return list;
    }

    static List<LessonState> with(List<LessonState> path, LessonState replacement) {
        return path.stream().map(l -> l.lessonId().equals(replacement.lessonId()) ? replacement : l).toList();
    }

    @Nested
    class WeakCriterion {

        @Test
        void shouldSuggestInterviewUnitWhenContentIsWeakest() {
            var r = LessonRecommender.recommend(freshPath(),
                    Map.of(Criterion.CONTENT, 42.0, Criterion.CLARITY, 80.0, Criterion.FLUENCY, 75.0), TODAY);

            assertThat(r).hasValueSatisfying(rec -> {
                assertThat(rec.unitId()).isEqualTo("u6");
                assertThat(rec.lessonId()).isEqualTo("u6-l1");
                assertThat(rec.reason()).isEqualTo(Reason.WEAK_CRITERION);
                assertThat(rec.criterion()).isEqualTo(Criterion.CONTENT);
            });
        }

        @Test
        void shouldMapEachTrainableCriterionToItsUnit() {
            Map<Criterion, String> expected = Map.of(Criterion.CLARITY, "u2", Criterion.TEMPO, "u3",
                    Criterion.ACCURACY, "u4", Criterion.FLUENCY, "u5", Criterion.CONTENT, "u6");

            expected.forEach((criterion, unit) -> assertThat(
                    LessonRecommender.recommend(freshPath(), Map.of(criterion, 30.0), TODAY))
                    .as(criterion.name()).hasValueSatisfying(r -> assertThat(r.unitId()).isEqualTo(unit)));
        }

        @Test
        void shouldIgnoreCameraBecauseNoUnitTrainsIt() {
            var r = LessonRecommender.recommend(freshPath(), Map.of(Criterion.CAMERA, 10.0, Criterion.TEMPO, 60.0),
                    TODAY);

            assertThat(r).hasValueSatisfying(rec -> assertThat(rec.criterion()).isEqualTo(Criterion.TEMPO));
        }

        @Test
        void shouldPickNextOpenLessonInsideTheUnit() {
            var path = with(freshPath(), new LessonState("u2-l1", "u2", 2, 1, "CLARITY", Status.COMPLETED, 88.0, null));
            path = with(path, new LessonState("u2-l2", "u2", 2, 2, "CLARITY", Status.OPEN, null, null));

            var r = LessonRecommender.recommend(path, Map.of(Criterion.CLARITY, 50.0), TODAY);

            assertThat(r).hasValueSatisfying(rec -> assertThat(rec.lessonId()).isEqualTo("u2-l2"));
        }

        @Test
        void shouldRepeatWeakestLessonWhenWholeUnitIsDone() {
            var path = freshPath();
            for (int l = 1; l <= 5; l++) {
                path = with(path, new LessonState("u5-l" + l, "u5", 5, l, "FLUENCY", Status.COMPLETED,
                        l == 3 ? 71.0 : 90.0, null));
            }

            var r = LessonRecommender.recommend(path, Map.of(Criterion.FLUENCY, 50.0), TODAY);

            assertThat(r).hasValueSatisfying(rec -> assertThat(rec.lessonId()).isEqualTo("u5-l3"));
        }
    }

    @Test
    void shouldPreferLessonDueForReview() {
        var path = with(freshPath(), new LessonState("u3-l1", "u3", 3, 1, "TEMPO", Status.OPEN, 55.0, TODAY));

        var r = LessonRecommender.recommend(path, Map.of(Criterion.CONTENT, 20.0), TODAY);

        assertThat(r).hasValueSatisfying(rec -> {
            assertThat(rec.lessonId()).isEqualTo("u3-l1");
            assertThat(rec.reason()).isEqualTo(Reason.REVIEW_DUE);
        });
    }

    @Test
    void shouldNotTreatTomorrowsReviewAsDue() {
        var path = with(freshPath(), new LessonState("u3-l1", "u3", 3, 1, "TEMPO", Status.OPEN, 55.0,
                TODAY.plusDays(1)));

        var r = LessonRecommender.recommend(path, Map.of(), TODAY);

        assertThat(r).hasValueSatisfying(rec -> assertThat(rec.reason()).isEqualTo(Reason.NEXT_IN_PATH));
    }

    @Test
    void shouldFollowThePathWhenNothingIsMeasuredOrEverythingIsStrong() {
        assertThat(LessonRecommender.recommend(freshPath(), Map.of(), TODAY))
                .hasValueSatisfying(rec -> {
                    assertThat(rec.lessonId()).isEqualTo("u1-l1");
                    assertThat(rec.reason()).isEqualTo(Reason.NEXT_IN_PATH);
                });
        assertThat(LessonRecommender.weakest(Map.of(Criterion.CLARITY, 95.0, Criterion.TEMPO, 91.0))).isEmpty();
    }
}
