package com.mayurborse.filingsrag.rag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingMetadata;
import com.mayurborse.filingsrag.filing.ManifestEntry;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.filing.TenKSection;
import com.mayurborse.filingsrag.filing.TenKSectionSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/**
 * Exercise 2: embed chunks and store them in the vector store.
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
     * source, then add the new chunks to the vector store in batches of {@code rag.ingest.batch-size}.
     */
    public IngestResult ingest(String filingText, FilingMetadata metadata) {
        List<TenKSection> sections = splitter.split(filingText);
        List<Document> chunks = chunker.chunk(sections, metadata);

        vectorStore.delete(new FilterExpressionBuilder().eq(MetadataKeys.SOURCE, metadata.source()).build());

        for (int from = 0; from < chunks.size(); from += batchSize) {
            int to = Math.min(from + batchSize, chunks.size());
            vectorStore.add(chunks.subList(from, to));
            log.info("{}: stored chunks {}-{} of {}", metadata.ticker(), from + 1, to, chunks.size());
        }
        return new IngestResult(metadata.ticker(), metadata.source(), sections.size(), chunks.size());
    }
}
