package com.mayurborse.filingsrag.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Body of POST /ask.
 *
 * @param question required
 * @param company  optional ticker filter, for example "AAPL"
 * @param topK     optional, 1 to 20; defaults to rag.retrieval.top-k
 */
public record AskRequest(@NotBlank String question, String company, @Min(1) @Max(20) Integer topK) {
}
