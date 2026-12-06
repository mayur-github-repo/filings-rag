package com.mayurborse.filingsrag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under the "rag" prefix in application.yml. Change them there (or with environment
 * variables such as RAG_CHUNKING_SIZE=800) and re-run the eval to see the effect.
 */
@ConfigurationProperties("rag")
public record RagProperties(
        @DefaultValue("samples") String samplesDir,
        @DefaultValue Chunking chunking,
        @DefaultValue Ingest ingest,
        @DefaultValue Retrieval retrieval) {

    /** Chunk size and overlap, in characters. */
    public record Chunking(@DefaultValue("1200") int size, @DefaultValue("200") int overlap) {
    }

    /** How many chunks go to the embedding model and vector store per call. */
    public record Ingest(@DefaultValue("32") int batchSize) {
    }

    /** How many chunks to retrieve and the lowest similarity score (0 to 1) to keep. */
    public record Retrieval(@DefaultValue("5") int topK, @DefaultValue("0.45") double similarityThreshold) {
    }
}
