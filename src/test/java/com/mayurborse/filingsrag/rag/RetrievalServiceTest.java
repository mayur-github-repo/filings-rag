package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.support.HashingEmbeddingModel;
import com.mayurborse.filingsrag.support.RecordingVectorStore;
import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.GLOBEX;
import static com.mayurborse.filingsrag.support.TestFilings.chunk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Exercise 3. The store is filled with hand-made chunks, so this exercise does not depend on 1 or 2.
 * Run with: ./gradlew test -Pex=ex3
 */
@Tag("ex3")
@DisplayName("Exercise 3: RetrievalService")
class RetrievalServiceTest {

    private final RecordingVectorStore store =
            new RecordingVectorStore(SimpleVectorStore.builder(new HashingEmbeddingModel()).build());

    /** default top-k 2, similarity threshold 0.2 */
    private final RetrievalService retrieval = new RetrievalService(store, TestFilings.properties(1200, 200, 32, 2, 0.2));

    @BeforeEach
    void fillStore() {
        store.add(List.of(
                chunk(ACME, "Item 1. Business", 0, "Acme had approximately 4,200 full-time employees."),
                chunk(ACME, "Item 1. Business", 1, "Acme is headquartered in Mojave, California."),
                chunk(ACME, "Item 7. MD&A", 2, "Acme total revenue for fiscal 2026 was $1,234 million."),
                chunk(ACME, "Item 1A. Risk Factors", 3, "A failed launch could damage the Acme reputation."),
                chunk(GLOBEX, "Item 1. Business", 0, "Globex had approximately 9,800 full-time employees."),
                chunk(GLOBEX, "Item 1. Business", 1, "Globex is headquartered in Cypress Creek, Oregon."),
                chunk(GLOBEX, "Item 7. MD&A", 2, "Globex total revenue for fiscal 2026 was $5,678 million.")));
    }

    @Test
    void bestMatchComesFirst() {
        List<Document> found = retrieval.retrieve("Where is Acme headquartered?", null, null);

        assertThat(found).isNotEmpty();
        assertThat(found.get(0).getText()).contains("Mojave");
    }

    @Test
    void usesTheConfiguredTopKWhenNoneIsGiven() {
        assertThat(retrieval.retrieve("full-time employees revenue headquartered", null, null)).hasSize(2);
    }

    @Test
    void topKFromTheCallerWins() {
        assertThat(retrieval.retrieve("full-time employees revenue headquartered", null, 3)).hasSize(3);
        assertThat(store.searches.get(store.searches.size() - 1).getTopK()).isEqualTo(3);
    }

    @Test
    void companyFilterKeepsOnlyThatCompany() {
        // the question names Acme, but the filter says Globex: the filter must win
        List<Document> found = retrieval.retrieve("How many full-time employees does Acme have?", "GLBX", 5);

        assertThat(found).isNotEmpty();
        assertThat(found).allSatisfy(d -> assertThat(d.getMetadata()).containsEntry(MetadataKeys.COMPANY, "GLBX"));
    }

    @Test
    void companyFilterIgnoresCaseAndSpaces() {
        List<Document> found = retrieval.retrieve("full-time employees", " glbx ", 5);

        assertThat(found).isNotEmpty();
        assertThat(found).allSatisfy(d -> assertThat(d.getMetadata()).containsEntry(MetadataKeys.COMPANY, "GLBX"));
    }

    @Test
    void noCompanyMeansEveryCompany() {
        List<Document> found = retrieval.retrieve("full-time employees", null, 5);

        assertThat(found).extracting(d -> d.getMetadata().get(MetadataKeys.COMPANY)).contains("ACME", "GLBX");
        assertThat(retrieval.retrieve("full-time employees", "", 5)).hasSameSizeAs(found);
    }

    @Test
    void unknownCompanyFindsNothing() {
        assertThat(retrieval.retrieve("full-time employees", "TSLA", 5)).isEmpty();
    }

    @Test
    void chunksBelowTheSimilarityThresholdAreDropped() {
        assertThat(retrieval.retrieve("zebra saxophone volcano", null, 5)).isEmpty();
        assertThat(store.searches.get(store.searches.size() - 1).getSimilarityThreshold()).isEqualTo(0.2);
    }

    @Test
    void blankQuestionIsRejected() {
        assertThatThrownBy(() -> retrieval.retrieve("  ", null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> retrieval.retrieve(null, null, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
