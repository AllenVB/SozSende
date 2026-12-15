package com.prova.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** SPEC 4: the scoring package must stay pure, with no framework, IO or network dependency. */
class ScoringPurityTest {

    private static final List<String> FORBIDDEN = List.of("import org.springframework", "import jakarta.",
            "import java.io.", "import java.net.", "import java.nio.", "import java.sql.", "import tools.jackson",
            "import com.fasterxml", "java.util.Random", "System.currentTimeMillis", "Instant.now", "LocalDate.now");

    @Test
    void shouldNotDependOnFrameworksIoOrClock() throws IOException {
        Path dir = Path.of("src/main/java/com/prova/scoring");
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.toList()) {
                String source = Files.readString(file);
                for (String forbidden : FORBIDDEN) {
                    assertThat(source).as("%s must not use %s", file.getFileName(), forbidden).doesNotContain(forbidden);
                }
            }
        }
    }
}
