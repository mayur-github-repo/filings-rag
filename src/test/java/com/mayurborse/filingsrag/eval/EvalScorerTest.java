package com.mayurborse.filingsrag.eval;

import java.util.List;

import com.mayurborse.filingsrag.rag.AskResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Exercise 5, part 1. Run with: ./gradlew test -Pex=ex5 */
@Tag("ex5")
@DisplayName("Exercise 5: EvalScorer")
class EvalScorerTest {

    private final EvalScorer scorer = new EvalScorer();

    private static final EvalQuestion SEGMENTS = new EvalQuestion("nvda-segments",
            "What are NVIDIA's two operating segments?", "NVDA",
            List.of("Compute & Networking", "Graphics"), false);

    private static final EvalQuestion IDK = new EvalQuestion("tsla-deliveries",
            "How many vehicles did Tesla deliver?", "TSLA", List.of(), true);

    private static List<Document> chunks(String... texts) {
        return java.util.Arrays.stream(texts).map(t -> Document.builder().text(t).build()).toList();
    }

    @Test
    void factMatchIgnoresCaseSpacesThousandsSeparatorsAndAmpersands() {
        assertThat(scorer.containsFact("About 167000 employees", "167,000")).isTrue();
        assertThat(scorer.containsFact("about 167,000  EMPLOYEES", "167,000 employees")).isTrue();
        assertThat(scorer.containsFact("Compute and Networking", "Compute & Networking")).isTrue();
        assertThat(scorer.containsFact("Apple’s segments", "Apple's segments")).isTrue();
    }

    @Test
    void factMatchFailsWhenTheFactIsMissing() {
        assertThat(scorer.containsFact("About 166,000 employees", "167,000")).isFalse();
        assertThat(scorer.containsFact("", "Graphics")).isFalse();
        assertThat(scorer.containsFact(null, "Graphics")).isFalse();
    }

    @Test
    void everyFactMustBePresentForAHit() {
        AskResponse half = new AskResponse("NVIDIA reports Compute & Networking.", List.of());
        AskResponse full = new AskResponse("Compute & Networking, and Graphics [1].", List.of());

        assertThat(scorer.score(SEGMENTS, List.of(), half).answerHit()).isFalse();
        assertThat(scorer.score(SEGMENTS, List.of(), full).answerHit()).isTrue();
    }

    @Test
    void retrievalHitLooksAtTheChunksNotTheAnswer() {
        AskResponse wrong = new AskResponse("I don't know.", List.of());

        QuestionScore score = scorer.score(SEGMENTS,
                chunks("Our two operating segments are", "Compute & Networking and Graphics."), wrong);

        assertThat(score.retrievalHit()).as("facts may be spread over several chunks").isTrue();
        assertThat(score.answerHit()).isFalse();
        assertThat(score.answer()).isEqualTo("I don't know.");
        assertThat(score.question()).isEqualTo(SEGMENTS);
    }

    @Test
    void iDontKnowQuestionHitsWhenNothingIsRetrievedAndTheModelSaysSo() {
        QuestionScore good = scorer.score(IDK, List.of(),
                new AskResponse("I don't know. The ingested filings do not answer that question.", List.of()));
        QuestionScore bad = scorer.score(IDK, chunks("Tesla delivered 2 million cars."),
                new AskResponse("Tesla delivered 2 million cars [1].", List.of()));

        assertThat(good.retrievalHit()).isTrue();
        assertThat(good.answerHit()).isTrue();
        assertThat(bad.retrievalHit()).isFalse();
        assertThat(bad.answerHit()).isFalse();
    }

    @Test
    void reportAddsUpTheHits() {
        List<QuestionScore> scores = List.of(
                new QuestionScore(SEGMENTS, "a", true, true),
                new QuestionScore(SEGMENTS, "b", true, false),
                new QuestionScore(SEGMENTS, "c", false, false),
                new QuestionScore(IDK, "d", true, true));

        EvalReport report = scorer.report(scores);

        assertThat(report.total()).isEqualTo(4);
        assertThat(report.retrievalHits()).isEqualTo(3);
        assertThat(report.answerHits()).isEqualTo(2);
        assertThat(report.retrievalHitRate()).isCloseTo(0.75, within(1e-9));
        assertThat(report.answerHitRate()).isCloseTo(0.5, within(1e-9));
        assertThat(report.toMarkdown(java.util.Map.of("top-k", "5")))
                .contains("Answer hit rate: 2/4 (50%)", "| nvda-segments |");
    }
}
