package com.prova.tools.calibration;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.prova.audio.AudioConverter;
import com.prova.audio.FfmpegAudioConverter;
import com.prova.evaluation.AnswerEvaluator;
import com.prova.evaluation.AnthropicClaudeGateway;
import com.prova.evaluation.ClaudeAnswerEvaluator;
import com.prova.evaluation.MockAnswerEvaluator;
import com.prova.scoring.ConfidenceClarityScorer;
import com.prova.scoring.ScoreCard;
import com.prova.scoring.ScoringConfig;
import com.prova.scoring.ScoringMode;
import com.prova.stt.AzureSpeechToText;
import com.prova.stt.MockSpeechToText;
import com.prova.stt.SpeechToTextProvider;
import com.prova.stt.SttProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * SPEC 12: scores every recording in a folder with the app and compares with instructor scores.
 *
 * <pre>
 * CalibrationCli &lt;recordings folder&gt; &lt;scores.csv&gt;
 * </pre>
 *
 * Uses the same providers as the API, chosen by the same environment variables (PROVA_STT_PROVIDER,
 * AZURE_SPEECH_KEY, AZURE_SPEECH_REGION, PROVA_EVALUATOR_PROVIDER, ANTHROPIC_API_KEY, PROVA_CLAUDE_MODEL).
 * Needs ffmpeg on PATH. Prints file names and numbers only, never transcripts.
 */
public final class CalibrationCli {

    static final String DEFAULT_ROLE = "GENERAL_HR";
    static final String DEFAULT_LEVEL = "JUNIOR";

    private CalibrationCli() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: CalibrationCli <recordings folder> <scores.csv>");
            System.exit(2);
        }
        int code = run(Path.of(args[0]), Path.of(args[1]), System.getenv(), new FfmpegAudioConverter(), System.out,
                System.err);
        System.exit(code);
    }

    static int run(Path folder, Path csv, Map<String, String> env, AudioConverter converter, PrintStream out,
            PrintStream err) throws IOException {
        JsonMapper json = JsonMapper.builder().build();
        ScoringConfig config = readResource(json, "scoring/scoring-v1.json", ScoringConfig.class);
        Map<String, String> readingTexts = texts(readResource(json, "seed/reading-texts.json", JsonNode.class));
        Map<String, String> questions = texts(readResource(json, "seed/questions.json", JsonNode.class));
        SpeechToTextProvider stt = stt(env, json);
        AnswerEvaluator evaluator = evaluator(env);
        if ("mock".equals(stt.id())) {
            err.println("WARNING: PROVA_STT_PROVIDER is mock; transcripts are invented, results are meaningless.");
        }
        AppScorer scorer = new AppScorer(converter, stt, "tr-TR", evaluator, config,
                new ConfidenceClarityScorer());

        List<RatingRow> ratings = RatingCsv.parse(Files.readAllLines(csv, StandardCharsets.UTF_8));
        Map<String, RatingRow> recordings = new LinkedHashMap<>();
        ratings.forEach(r -> recordings.putIfAbsent(r.file(), r));
        Map<String, ScoreCard> scores = new HashMap<>();
        String version = null;
        for (RatingRow r : recordings.values()) {
            Path audio = folder.resolve(r.file()).normalize();
            if (!audio.startsWith(folder.normalize()) || !Files.isRegularFile(audio)) {
                err.printf("skip %s: file not found%n", r.file());
                continue;
            }
            String expected = r.mode() == ScoringMode.READING ? readingTexts.get(r.reference()) : null;
            String question = r.mode() == ScoringMode.INTERVIEW ? questions.get(r.reference()) : null;
            if (expected == null && question == null) {
                err.printf("skip %s: unknown reference %s%n", r.file(), r.reference());
                continue;
            }
            try {
                AppScorer.Outcome outcome = scorer.score(audio, r.mode(), expected, question, DEFAULT_ROLE,
                        DEFAULT_LEVEL);
                if (outcome instanceof AppScorer.Scored s) {
                    scores.put(r.file(), s.card());
                    version = s.card().scoringVersion();
                    out.printf("%s: %s%n", r.file(), s.card().total());
                } else if (outcome instanceof AppScorer.Insufficient i) {
                    out.printf("%s: not scored (%s)%n", r.file(), i.reason());
                }
            } catch (IOException | RuntimeException e) {
                err.printf("skip %s: %s%n", r.file(), e.getClass().getSimpleName());
            }
        }
        out.println();
        out.print(CalibrationReport.format(CalibrationReport.compare(ratings, scores), recordings.size(),
                scores.size(), version));
        return 0;
    }

    private static SpeechToTextProvider stt(Map<String, String> env, JsonMapper json) {
        String provider = env.getOrDefault("PROVA_STT_PROVIDER", "mock");
        return switch (provider) {
            case "mock" -> new MockSpeechToText();
            case "azure" -> new AzureSpeechToText(new SttProperties("azure", "tr-TR",
                    new SttProperties.Azure(require(env, "AZURE_SPEECH_KEY"),
                            env.getOrDefault("AZURE_SPEECH_REGION", "westeurope"), env.get("AZURE_SPEECH_ENDPOINT"),
                            "2024-11-15", Duration.ofSeconds(60), 0.36, List.of())), json);
            default -> throw new IllegalArgumentException("Unknown PROVA_STT_PROVIDER: " + provider);
        };
    }

    private static AnswerEvaluator evaluator(Map<String, String> env) {
        String provider = env.getOrDefault("PROVA_EVALUATOR_PROVIDER", "mock");
        return switch (provider) {
            case "mock" -> new MockAnswerEvaluator();
            case "claude" -> {
                String model = env.getOrDefault("PROVA_CLAUDE_MODEL", "claude-opus-5-5");
                var client = AnthropicOkHttpClient.builder().apiKey(require(env, "ANTHROPIC_API_KEY"))
                        .timeout(Duration.ofSeconds(60)).build();
                yield new ClaudeAnswerEvaluator(new AnthropicClaudeGateway(client, model, 8000, true, "medium"),
                        model, (request, in, outTokens) -> { });
            }
            default -> throw new IllegalArgumentException("Unknown PROVA_EVALUATOR_PROVIDER: " + provider);
        };
    }

    private static String require(Map<String, String> env, String name) {
        String v = env.get(name);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return v;
    }

    private static <T> T readResource(JsonMapper json, String path, Class<T> type) throws IOException {
        try (InputStream in = Objects.requireNonNull(CalibrationCli.class.getClassLoader().getResourceAsStream(path),
                path)) {
            return json.readValue(in, type);
        }
    }

    private static Map<String, String> texts(JsonNode array) {
        Map<String, String> byId = new HashMap<>();
        array.forEach(n -> byId.put(n.get("id").asString(), n.get("text").asString()));
        return byId;
    }
}
