package com.mayurborse.filingsrag.eval;

import java.util.List;
import java.util.Map;

/** Totals for one eval run. Given code. */
public record EvalReport(List<QuestionScore> scores, int retrievalHits, int answerHits) {

    public int total() {
        return scores.size();
    }

    public double retrievalHitRate() {
        return total() == 0 ? 0.0 : (double) retrievalHits / total();
    }

    public double answerHitRate() {
        return total() == 0 ? 0.0 : (double) answerHits / total();
    }

    public String toMarkdown(Map<String, String> settings) {
        StringBuilder sb = new StringBuilder("# Eval run\n\n## Settings\n\n");
        settings.forEach((k, v) -> sb.append("- ").append(k).append(": ").append(v).append('\n'));
        sb.append("\n## Result\n\n")
                .append(String.format("- Retrieval hit rate: %d/%d (%.0f%%)%n", retrievalHits, total(), 100 * retrievalHitRate()))
                .append(String.format("- Answer hit rate: %d/%d (%.0f%%)%n", answerHits, total(), 100 * answerHitRate()))
                .append("\n| id | retrieval | answer | answer text |\n|---|---|---|---|\n");
        for (QuestionScore s : scores) {
            String answer = s.answer() == null ? "" : s.answer().replace("\n", " ").replace("|", "/");
            if (answer.length() > 160) {
                answer = answer.substring(0, 157) + "...";
            }
            sb.append("| ").append(s.question().id())
                    .append(" | ").append(s.retrievalHit() ? "hit" : "miss")
                    .append(" | ").append(s.answerHit() ? "hit" : "miss")
                    .append(" | ").append(answer).append(" |\n");
        }
        return sb.toString();
    }
}
