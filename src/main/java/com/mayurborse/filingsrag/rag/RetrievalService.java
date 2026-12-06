package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/**
 * Exercise 3: top-k similarity search, optionally filtered to one company.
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
     * @param question the user's question; must not be blank
     * @param company  ticker to filter on (any case), or null/blank for all companies
     * @param topK     how many chunks to return at most, or null for {@code rag.retrieval.top-k}
     * @return the best matching chunks, best first, each scoring at least
     *         {@code rag.retrieval.similarity-threshold}
     */
    public List<Document> retrieve(String question, String company, Integer topK) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question must not be blank");
        }
        SearchRequest.Builder request = SearchRequest.builder()
                .query(question)
                .topK(topK != null ? topK : settings.topK())
                .similarityThreshold(settings.similarityThreshold());
        if (company != null && !company.isBlank()) {
            request.filterExpression(new FilterExpressionBuilder()
                    .eq(MetadataKeys.COMPANY, company.strip().toUpperCase())
                    .build());
        }
        return vectorStore.similaritySearch(request.build());
    }
}
