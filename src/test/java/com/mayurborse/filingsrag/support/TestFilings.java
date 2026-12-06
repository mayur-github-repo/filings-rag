package com.mayurborse.filingsrag.support;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingMetadata;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

/** Small made-up 10-K texts and helpers shared by the tests. */
public final class TestFilings {

    public static final FilingMetadata ACME =
            new FilingMetadata("ACME", "Acme Rockets Corp", "10-K", "2026", "acme-10k-2026.htm");
    public static final FilingMetadata GLOBEX =
            new FilingMetadata("GLBX", "Globex Corp", "10-K", "2026", "glbx-10k-2026.htm");

    private TestFilings() {
    }

    public static RagProperties properties(int chunkSize, int overlap, int batchSize, int topK, double threshold) {
        return new RagProperties("samples",
                new RagProperties.Chunking(chunkSize, overlap),
                new RagProperties.Ingest(batchSize),
                new RagProperties.Retrieval(topK, threshold));
    }

    /** n made-up words "prefix0001 prefix0002 ...". Easy to check that no word is lost. */
    public static String words(String prefix, int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> String.format("%s%04d", prefix, i))
                .collect(Collectors.joining(" "));
    }

    /** A 10-K shaped text: cover page, table of contents, then Items 1, 1A and 7. */
    public static String acmeText() {
        return """
                UNITED STATES SECURITIES AND EXCHANGE COMMISSION
                FORM 10-K
                Acme Rockets Corp
                TABLE OF CONTENTS
                Item 1.
                Business
                Item 1A.
                Risk Factors
                Item 7.
                Management's Discussion and Analysis

                Item 1. Business
                Acme Rockets Corp designs and launches reusable rockets for satellite operators.
                Acme is headquartered in Mojave, California.
                As of December 31, 2026, Acme had approximately 4,200 full-time employees.

                Item 1A. Risk Factors
                %s
                A failed launch could damage our reputation with satellite operators.

                Item 7. Management's Discussion and Analysis of Financial Condition and Results of Operations
                Total revenue for fiscal 2026 was $1,234 million, up 18 percent from fiscal 2025.
                Launch services revenue grew because of more missions for satellite operators.
                """.formatted(words("risk", 400));
    }

    public static String globexText() {
        return """
                FORM 10-K
                Globex Corp

                Item 1. Business
                Globex Corp sells industrial chemicals and household cleaning products.
                Globex is headquartered in Cypress Creek, Oregon.
                As of December 31, 2026, Globex had approximately 9,800 full-time employees.

                Item 1A. Risk Factors
                Changes in chemical safety regulation could raise our costs.

                Item 7. Management's Discussion and Analysis of Financial Condition and Results of Operations
                Total revenue for fiscal 2026 was $5,678 million, down 3 percent from fiscal 2025.
                """;
    }

    /** A ready-made chunk, for tests that must not depend on the chunker exercise. */
    public static Document chunk(FilingMetadata filing, String section, int index, String text) {
        return Document.builder()
                .id(java.util.UUID.nameUUIDFromBytes((filing.source() + "#" + index).getBytes()).toString())
                .text(text)
                .metadata(MetadataKeys.COMPANY, filing.ticker())
                .metadata(MetadataKeys.COMPANY_NAME, filing.companyName())
                .metadata(MetadataKeys.FORM, filing.form())
                .metadata(MetadataKeys.FISCAL_YEAR, filing.fiscalYear())
                .metadata(MetadataKeys.SECTION, section)
                .metadata(MetadataKeys.CHUNK_INDEX, index)
                .metadata(MetadataKeys.SOURCE, filing.source())
                .build();
    }

    /** Every chunk stored for one source file. */
    public static List<Document> storedChunks(VectorStore store, String source) {
        return store.similaritySearch(SearchRequest.builder()
                .query("acme globex company revenue employees risk")
                .topK(10_000)
                .similarityThresholdAll()
                .filterExpression(new FilterExpressionBuilder().eq(MetadataKeys.SOURCE, source).build())
                .build());
    }
}
