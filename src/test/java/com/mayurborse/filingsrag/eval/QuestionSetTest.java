package com.mayurborse.filingsrag.eval;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingTextExtractor;
import com.mayurborse.filingsrag.filing.ManifestEntry;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Exercise 5, part 2: the question set in eval/questions.json. */
@Tag("ex5")
@DisplayName("Exercise 5: eval/questions.json")
class QuestionSetTest {

    private static final Path QUESTIONS = Path.of("eval", "questions.json");

    private final List<EvalQuestion> questions = EvalRunner.loadQuestions(new ObjectMapper(), QUESTIONS);

    @Test
    void hasTenWellFormedQuestions() {
        assertThat(questions).as("write at least 10 questions in eval/questions.json").hasSizeGreaterThanOrEqualTo(10);

        Set<String> ids = new HashSet<>();
        assertThat(questions).allSatisfy(q -> {
            assertThat(q.id()).isNotBlank();
            assertThat(ids.add(q.id())).as("duplicate id %s", q.id()).isTrue();
            assertThat(q.question()).isNotBlank();
            assertThat(q.company()).isNotBlank();
            if (q.expectIdk()) {
                assertThat(q.expectedFacts()).as("%s expects I don't know, so it has no facts", q.id()).isEmpty();
            } else {
                assertThat(q.expectedFacts()).as("%s needs at least one expected fact", q.id()).isNotEmpty();
            }
        });
    }

    @Test
    void coversEveryCompanyAndAtLeastOneUnanswerableQuestion() {
        assertThat(questions).filteredOn(EvalQuestion::expectIdk).isNotEmpty();
        Set<String> companies = questions.stream().filter(q -> !q.expectIdk())
                .map(EvalQuestion::company).collect(Collectors.toSet());
        assertThat(companies).as("ask about each of the three sample companies").contains("AAPL", "MSFT", "NVDA");
    }

    @Test
    void everyExpectedFactIsReallyInTheFiling() {
        assumeTrue(Files.exists(Path.of("samples", "manifest.json")),
                "samples not downloaded: run scripts/download_samples.py");
        RagProperties props = TestFilings.properties(1200, 200, 32, 5, 0.45);
        SampleRepository samples = new SampleRepository(props, new ObjectMapper(), new FilingTextExtractor());
        Map<String, String> textByTicker = samples.manifest().stream()
                .collect(Collectors.toMap(ManifestEntry::ticker, e -> simplify(samples.text(e))));

        for (EvalQuestion q : questions) {
            if (q.expectIdk()) {
                continue;
            }
            String text = textByTicker.get(q.company());
            assertThat(text).as("%s: no downloaded filing for %s", q.id(), q.company()).isNotNull();
            for (String fact : q.expectedFacts()) {
                assertThat(text).as("%s: fact '%s' is not in the %s filing", q.id(), fact, q.company())
                        .contains(simplify(fact));
            }
        }
    }

    private static String simplify(String s) {
        return s.toLowerCase(Locale.ROOT).replace("&", " and ").replaceAll("(?<=\\d),(?=\\d{3})", "")
                .replaceAll("\\s+", " ");
    }
}
