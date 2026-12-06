package com.mayurborse.filingsrag.eval;

import java.util.List;

import com.mayurborse.filingsrag.rag.AskResponse;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

/**
 * Exercise 5: score answers against the expected facts and add up the hit rates.
 *
 * <p>Tests: EvalScorerTest and QuestionSetTest. Run them with {@code ./gradlew test -Pex=ex5}.
 * See LAB.md.
 */
@Component
public class EvalScorer {

    /**
     * True when the fact appears in the text. Compare loosely: ignore case and extra spaces, treat
     * "167,000" and "167000" as equal, "&amp;" and "and" as equal, and curly and straight apostrophes
     * as equal. A null text contains nothing.
     */
    public boolean containsFact(String text, String fact) {
        // TODO Exercise 5
        throw new UnsupportedOperationException("TODO Exercise 5: EvalScorer.containsFact");
    }

    /**
     * Normal question: retrievalHit when the retrieved chunks together contain every expected fact,
     * answerHit when the answer contains every expected fact.
     * "I don't know" question (expectIdk): retrievalHit when nothing was retrieved, answerHit when the
     * answer starts with "I don't know".
     */
    public QuestionScore score(EvalQuestion question, List<Document> retrieved, AskResponse response) {
        // TODO Exercise 5
        throw new UnsupportedOperationException("TODO Exercise 5: EvalScorer.score");
    }

    /** Count the hits into an EvalReport. */
    public EvalReport report(List<QuestionScore> scores) {
        // TODO Exercise 5
        throw new UnsupportedOperationException("TODO Exercise 5: EvalScorer.report");
    }
}
