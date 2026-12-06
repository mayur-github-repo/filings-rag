package com.mayurborse.filingsrag.eval;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.mayurborse.filingsrag.rag.AskResponse;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

/**
 * Exercise 5: score answers against the expected facts and add up the hit rates.
 */
@Component
public class EvalScorer {

    /**
     * Lower case, straight quotes, "&amp;" as "and", no thousands separators inside numbers, single
     * spaces. "Compute &amp; Networking" and "compute and networking" then compare equal, and so do
     * "167,000" and "167000".
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace("&", " and ")
                .replaceAll("(?<=\\d),(?=\\d{3})", "")
                .replaceAll("\\s+", " ")
                .strip();
    }

    public boolean containsFact(String text, String fact) {
        return normalize(text).contains(normalize(fact));
    }

    public QuestionScore score(EvalQuestion question, List<Document> retrieved, AskResponse response) {
        String answer = response == null || response.answer() == null ? "" : response.answer();
        if (question.expectIdk()) {
            boolean said = normalize(answer).startsWith("i don't know");
            return new QuestionScore(question, answer, retrieved.isEmpty(), said);
        }
        String context = retrieved.stream().map(Document::getText).collect(Collectors.joining("\n"));
        boolean retrievalHit = question.expectedFacts().stream().allMatch(f -> containsFact(context, f));
        boolean answerHit = question.expectedFacts().stream().allMatch(f -> containsFact(answer, f));
        return new QuestionScore(question, answer, retrievalHit, answerHit);
    }

    public EvalReport report(List<QuestionScore> scores) {
        int retrievalHits = (int) scores.stream().filter(QuestionScore::retrievalHit).count();
        int answerHits = (int) scores.stream().filter(QuestionScore::answerHit).count();
        return new EvalReport(List.copyOf(scores), retrievalHits, answerHits);
    }
}
