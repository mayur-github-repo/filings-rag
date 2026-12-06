package com.mayurborse.filingsrag.eval;

/**
 * Result for one question.
 *
 * @param retrievalHit true when the retrieved chunks contain every expected fact (or, for an
 *                     "I don't know" question, when nothing was retrieved)
 * @param answerHit    true when the answer contains every expected fact (or, for an
 *                     "I don't know" question, when the answer starts with "I don't know")
 */
public record QuestionScore(EvalQuestion question, String answer, boolean retrievalHit, boolean answerHit) {
}
