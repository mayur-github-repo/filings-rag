package com.mayurborse.filingsrag.rag;

/**
 * One chunk the answer is based on.
 *
 * @param n          the number the answer uses for this chunk, as in "[2]"
 * @param company    ticker
 * @param section    10-K section the chunk came from
 * @param source     file name of the filing
 * @param chunkIndex position of the chunk in the filing
 * @param score      similarity score from the vector store (higher is closer), may be null
 * @param text       the chunk text
 */
public record Citation(int n, String company, String section, String source, Integer chunkIndex, Double score,
                       String text) {
}
