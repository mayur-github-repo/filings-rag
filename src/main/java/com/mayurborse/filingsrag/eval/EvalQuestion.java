package com.mayurborse.filingsrag.eval;

import java.util.List;

/**
 * One row of eval/questions.json.
 *
 * @param id            short unique id, for example "aapl-employees"
 * @param question      the question to ask
 * @param company       ticker the question is about; it is passed as the company filter
 * @param expectedFacts strings that must all appear in a correct answer, for example ["167,000"]
 * @param expectIdk     true when the filings cannot answer the question and the right answer is
 *                      "I don't know"; expectedFacts is then empty
 */
public record EvalQuestion(String id, String question, String company, List<String> expectedFacts,
                           boolean expectIdk) {

    public EvalQuestion {
        expectedFacts = expectedFacts == null ? List.of() : List.copyOf(expectedFacts);
    }
}
