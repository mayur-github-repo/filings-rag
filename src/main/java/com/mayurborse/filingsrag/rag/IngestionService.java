package com.mayurborse.filingsrag.rag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingMetadata;
import com.mayurborse.filingsrag.filing.ManifestEntry;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.filing.TenKSectionSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

/**
 * Exercise 2: embed chunks and store them in the vector store.
 *
 * <p>Tests: IngestionServiceTest (and PgVectorIntegrationTest once exercise 3 is done).
 * Run them with {@code ./gradlew test -Pex=ex2}. See LAB.md.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final TenKSectionSplitter splitter;
    private final FilingChunker chunker;
    private final VectorStore vectorStore;
    private final SampleRepository samples;
    private final int batchSize;

    public IngestionService(TenKSectionSplitter splitter, FilingChunker chunker, VectorStore vectorStore,
                            SampleRepository samples, RagProperties properties) {
        this.splitter = splitter;
        this.chunker = chunker;
        this.vectorStore = vectorStore;
        this.samples = samples;
        this.batchSize = properties.ingest().batchSize();
    }

    /**
     * Given: ingest the filings listed in samples/manifest.json. An empty list means all of them.
     */
    public List<IngestResult> ingestSamples(Collection<String> tickers) {
        List<IngestResult> results = new ArrayList<>();
        for (ManifestEntry entry : samples.manifest()) {
            boolean wanted = tickers == null || tickers.isEmpty()
                    || tickers.stream().anyMatch(t -> t.equalsIgnoreCase(entry.ticker()));
            if (wanted) {
                results.add(ingest(samples.text(entry), entry.toMetadata()));
            }
        }
        return results;
    }

    /**
     * Split the filing into sections, chunk it, remove chunks left from an earlier ingest of the same
     * source, then add the new chunks to the vector store in batches of {@code batchSize}.
     *
     * <p>The vector store calls the embedding model for you when you add documents.
     */
    public IngestResult ingest(String filingText, FilingMetadata metadata) {
        // TODO Exercise 2
        //  1. sections = splitter.split(filingText)
        //  2. chunks = chunker.chunk(sections, metadata)
        //  3. delete what is stored for metadata.source() (FilterExpressionBuilder, MetadataKeys.SOURCE)
        //  4. vectorStore.add(...) in batches of batchSize; log progress with `log`
        //  5. return new IngestResult(ticker, source, number of sections, number of chunks)
        throw new UnsupportedOperationException("TODO Exercise 2: IngestionService.ingest");
    }
}
