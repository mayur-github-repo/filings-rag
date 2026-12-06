package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingTextExtractor;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.filing.TenKSectionSplitter;
import com.mayurborse.filingsrag.support.HashingEmbeddingModel;
import com.mayurborse.filingsrag.support.RecordingVectorStore;
import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.GLOBEX;
import static com.mayurborse.filingsrag.support.TestFilings.storedChunks;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercise 2. Runs against SimpleVectorStore (in memory) with a stub embedding model, so it needs
 * neither Postgres nor Ollama. PgVectorIntegrationTest runs the same flow against real pgvector.
 * Needs exercise 1. Run with: ./gradlew test -Pex=ex2
 */
@Tag("ex2")
@DisplayName("Exercise 2: IngestionService")
class IngestionServiceTest {

    private final RecordingVectorStore store =
            new RecordingVectorStore(SimpleVectorStore.builder(new HashingEmbeddingModel()).build());

    private IngestionService service(int chunkSize, int batchSize) {
        RagProperties props = TestFilings.properties(chunkSize, chunkSize / 5, batchSize, 5, 0.2);
        SampleRepository samples = new SampleRepository(props, new ObjectMapper(), new FilingTextExtractor());
        return new IngestionService(new TenKSectionSplitter(), new FilingChunker(props), store, samples, props);
    }

    @Test
    void storesEveryChunkOfTheFiling() {
        IngestResult result = service(400, 32).ingest(TestFilings.acmeText(), ACME);

        assertThat(result.ticker()).isEqualTo("ACME");
        assertThat(result.source()).isEqualTo("acme-10k-2026.htm");
        assertThat(result.sections()).isEqualTo(4); // cover, Item 1, Item 1A, Item 7
        assertThat(result.chunks()).isGreaterThan(5);
        assertThat(storedChunks(store, ACME.source())).hasSize(result.chunks());
    }

    @Test
    void storedChunksKeepTheirMetadata() {
        service(400, 32).ingest(TestFilings.acmeText(), ACME);

        List<Document> stored = storedChunks(store, ACME.source());
        assertThat(stored).allSatisfy(d -> assertThat(d.getMetadata())
                .containsEntry(MetadataKeys.COMPANY, "ACME")
                .containsKeys(MetadataKeys.SECTION, MetadataKeys.CHUNK_INDEX, MetadataKeys.FORM));
        assertThat(stored).extracting(d -> d.getMetadata().get(MetadataKeys.SECTION))
                .contains("Item 1. Business", "Item 1A. Risk Factors");
    }

    @Test
    void addsChunksInBatches() {
        IngestResult result = service(400, 4).ingest(TestFilings.acmeText(), ACME);

        assertThat(store.addBatchSizes).isNotEmpty();
        assertThat(store.addBatchSizes).allSatisfy(size -> assertThat(size).isBetween(1, 4));
        assertThat(store.addBatchSizes.stream().mapToInt(Integer::intValue).sum()).isEqualTo(result.chunks());
        assertThat(store.addBatchSizes).hasSize((result.chunks() + 3) / 4);
    }

    @Test
    void ingestingTheSameFilingTwiceDoesNotDuplicateChunks() {
        IngestionService service = service(400, 32);
        IngestResult first = service.ingest(TestFilings.acmeText(), ACME);
        service.ingest(TestFilings.acmeText(), ACME);

        assertThat(storedChunks(store, ACME.source())).hasSize(first.chunks());
    }

    @Test
    void reIngestWithBiggerChunksRemovesTheOldSmallerChunks() {
        IngestResult small = service(300, 32).ingest(TestFilings.acmeText(), ACME);
        IngestResult big = service(1200, 32).ingest(TestFilings.acmeText(), ACME);

        assertThat(big.chunks()).isLessThan(small.chunks());
        assertThat(storedChunks(store, ACME.source()))
                .as("chunks left over from the first ingest must be deleted")
                .hasSize(big.chunks());
    }

    @Test
    void reIngestLeavesOtherFilingsAlone() {
        IngestionService service = service(400, 32);
        IngestResult globex = service.ingest(TestFilings.globexText(), GLOBEX);
        service.ingest(TestFilings.acmeText(), ACME);
        service.ingest(TestFilings.acmeText(), ACME);

        assertThat(storedChunks(store, GLOBEX.source())).hasSize(globex.chunks());
    }
}
