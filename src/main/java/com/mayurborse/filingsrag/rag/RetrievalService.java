package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.mayurborse.filingsrag.config.RagProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/**
 * Exercise 3: top-k similarity search, optionally filtered to one company.
 *
 * <p>Tests: RetrievalServiceTest and PgVectorIntegrationTest. Run them with
 * {@code ./gradlew test -Pex=ex3}. See LAB.md.
 */
@Service
public class RetrievalService {

    private final VectorStore vectorStore;
    private final RagProperties.Retrieval settings;

    public RetrievalService(VectorStore vectorStore, RagProperties properties) {
        this.vectorStore = vectorStore;
        this.settings = properties.retrieval();
    }

    /**
     * @param question the user's question; throw IllegalArgumentException when it is null or blank
     * @param company  ticker to filter on (any case, may have spaces around it), or null/blank for all
     *                 companies. Chunks store the ticker in upper case under MetadataKeys.COMPANY.
     * @param topK     how many chunks to return at most, or null for settings.topK()
     * @return the best matching chunks, best first, each scoring at least settings.similarityThreshold()
     */
    public List<Document> retrieve(String question, String company, Integer topK) {
        // TODO Exercise 3: build a SearchRequest and call vectorStore.similaritySearch(...)
        throw new UnsupportedOperationException("TODO Exercise 3: RetrievalService.retrieve");
    }
}
