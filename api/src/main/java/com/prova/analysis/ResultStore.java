package com.prova.analysis;

import com.prova.evaluation.EvaluationResult;
import com.prova.scoring.CameraMetrics;
import com.prova.scoring.ScoreCard;
import com.prova.scoring.SpeechMetrics;
import com.prova.stt.Transcript;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Analysis results. JSON columns are written and read explicitly (no ORM JSON mapping). */
@Repository
@RequiredArgsConstructor
public class ResultStore {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public record StoredWord(String text, long startMs, long endMs, Double confidence) {
    }

    public record StoredStep(String op, String expected, String recognized) {
    }

    public record MetricsSummary(int wordCount, long speechSpanMs, long voicedMs, int syllables,
            Double syllablesPerSecond, Double meanConfidence, int fillerSoundsRecognized,
            int fillerSoundsFromVoicedGaps, Double snrDb) {
    }

    /** Everything stored for one attempt; absent parts are null. */
    public record Stored(String transcriptText, JsonNode words, JsonNode metrics, BigDecimal total,
            JsonNode criteria, JsonNode priorityFix, String scoringVersion, JsonNode evaluation,
            String evaluationProvider) {
    }

    public void saveTranscript(UUID attemptId, Transcript t) {
        List<StoredWord> words = t.words().stream()
                .map(w -> new StoredWord(w.text(), w.startMs(), w.endMs(), w.confidence())).toList();
        jdbc.sql("""
                insert into transcripts (attempt_id, text, words, provider)
                values (:id, :text, cast(:words as jsonb), :provider)
                on conflict (attempt_id) do update set text = excluded.text, words = excluded.words,
                  provider = excluded.provider
                """)
                .param("id", attemptId).param("text", t.text()).param("words", json.writeValueAsString(words))
                .param("provider", t.provider()).update();
    }

    public void saveMetrics(UUID attemptId, SpeechMetrics m, Double snrDb, CameraMetrics camera) {
        List<StoredStep> alignment = m.alignment() == null ? null : m.alignment().steps().stream()
                .map(s -> new StoredStep(s.op().name(), s.expected(), s.recognized())).toList();
        MetricsSummary summary = new MetricsSummary(m.wordCount(), m.speechSpanMs(), m.voicedMs(), m.syllables(),
                m.syllablesPerSecond(), m.meanConfidence(), m.fillerSoundsRecognized(),
                m.fillerSoundsFromVoicedGaps(), snrDb);
        jdbc.sql("""
                insert into attempt_metrics (attempt_id, syllables_per_sec, filler_sounds, filler_words, long_pauses,
                  repetitions, alignment, camera, summary)
                values (:id, :rate, :fillerSounds, cast(:fillerWords as jsonb), cast(:pauses as jsonb), :reps,
                  cast(:alignment as jsonb), cast(:camera as jsonb), cast(:summary as jsonb))
                on conflict (attempt_id) do update set syllables_per_sec = excluded.syllables_per_sec,
                  filler_sounds = excluded.filler_sounds, filler_words = excluded.filler_words,
                  long_pauses = excluded.long_pauses, repetitions = excluded.repetitions,
                  alignment = excluded.alignment, camera = excluded.camera, summary = excluded.summary
                """)
                .param("id", attemptId)
                .param("rate", m.syllablesPerSecond() == null ? null
                        : BigDecimal.valueOf(m.syllablesPerSecond()).setScale(2, java.math.RoundingMode.HALF_UP))
                .param("fillerSounds", m.fillerSounds())
                .param("fillerWords", json.writeValueAsString(m.fillerWords()))
                .param("pauses", json.writeValueAsString(m.longPauses()))
                .param("reps", m.repetitions().size())
                .param("alignment", alignment == null ? null : json.writeValueAsString(alignment))
                .param("camera", camera == null ? null : json.writeValueAsString(camera))
                .param("summary", json.writeValueAsString(summary))
                .update();
    }

    public void saveScore(UUID attemptId, ScoreCard card) {
        jdbc.sql("""
                insert into attempt_scores (attempt_id, total, criteria, scoring_version, priority_fix)
                values (:id, :total, cast(:criteria as jsonb), :version, cast(:fix as jsonb))
                on conflict (attempt_id) do update set total = excluded.total, criteria = excluded.criteria,
                  scoring_version = excluded.scoring_version, priority_fix = excluded.priority_fix
                """)
                .param("id", attemptId).param("total", card.total())
                .param("criteria", json.writeValueAsString(card.criteria()))
                .param("version", card.scoringVersion())
                .param("fix", card.priorityFix() == null ? null : json.writeValueAsString(card.priorityFix()))
                .update();
    }

    public void saveEvaluation(UUID attemptId, EvaluationResult result, String provider, String model,
            String promptVersion) {
        jdbc.sql("""
                insert into content_evaluations (attempt_id, result, provider, model, prompt_version)
                values (:id, cast(:result as jsonb), :provider, :model, :prompt)
                on conflict (attempt_id) do update set result = excluded.result, provider = excluded.provider,
                  model = excluded.model, prompt_version = excluded.prompt_version
                """)
                .param("id", attemptId).param("result", json.writeValueAsString(result))
                .param("provider", provider).param("model", model).param("prompt", promptVersion).update();
    }

    public void saveUsage(UUID attemptId, String provider, double units, double estimatedCost) {
        jdbc.sql("""
                insert into usage_costs (attempt_id, provider, units, estimated_cost)
                values (:id, :provider, :units, :cost)
                """)
                .param("id", attemptId).param("provider", provider)
                .param("units", BigDecimal.valueOf(units).setScale(3, java.math.RoundingMode.HALF_UP))
                .param("cost", BigDecimal.valueOf(estimatedCost).setScale(5, java.math.RoundingMode.HALF_UP))
                .update();
    }

    public Optional<Stored> load(UUID attemptId) {
        return jdbc.sql("""
                select t.text as transcript_text, t.words::text as words,
                  json_build_object('syllablesPerSecond', m.syllables_per_sec, 'fillerSounds', m.filler_sounds,
                    'fillerWords', m.filler_words, 'longPauses', m.long_pauses, 'repetitions', m.repetitions,
                    'alignment', m.alignment, 'camera', m.camera, 'summary', m.summary)::text as metrics,
                  m.attempt_id as metrics_id,
                  s.total, s.criteria::text as criteria, s.priority_fix::text as priority_fix, s.scoring_version,
                  e.result::text as evaluation, e.provider as evaluation_provider
                from attempts a
                left join transcripts t on t.attempt_id = a.id
                left join attempt_metrics m on m.attempt_id = a.id
                left join attempt_scores s on s.attempt_id = a.id
                left join content_evaluations e on e.attempt_id = a.id
                where a.id = :id
                """)
                .param("id", attemptId)
                .query((rs, i) -> new Stored(rs.getString("transcript_text"), node(rs.getString("words")),
                        rs.getObject("metrics_id") == null ? null : node(rs.getString("metrics")),
                        rs.getBigDecimal("total"), node(rs.getString("criteria")), node(rs.getString("priority_fix")),
                        rs.getString("scoring_version"), node(rs.getString("evaluation")),
                        rs.getString("evaluation_provider")))
                .optional();
    }

    /** Scores of many attempts at once, for lists and the progress chart. */
    public Map<UUID, BigDecimal> totals(List<UUID> attemptIds) {
        if (attemptIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, BigDecimal> out = new java.util.HashMap<>();
        jdbc.sql("select attempt_id, total from attempt_scores where attempt_id in (:ids)")
                .param("ids", attemptIds)
                .query((rs, i) -> Map.entry(rs.getObject("attempt_id", UUID.class), rs.getBigDecimal("total")))
                .list().forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    private JsonNode node(String raw) {
        return raw == null ? null : json.readTree(raw);
    }
}
