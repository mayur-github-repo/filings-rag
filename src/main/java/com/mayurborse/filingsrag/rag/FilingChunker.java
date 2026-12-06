package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingMetadata;
import com.mayurborse.filingsrag.filing.TenKSection;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Exercise 1: split each 10-K section into overlapping chunks and tag every chunk with metadata.
 *
 * <p>Tests: FilingChunkerTest. Run them with {@code ./gradlew test -Pex=ex1}. See LAB.md.
 */
@Component
public class FilingChunker {

    private final int size;
    private final int overlap;

    @Autowired
    public FilingChunker(RagProperties properties) {
        this(properties.chunking().size(), properties.chunking().overlap());
    }

    public FilingChunker(int size, int overlap) {
        // TODO Exercise 1: throw IllegalArgumentException when size <= 0, overlap < 0 or overlap >= size.
        this.size = size;
        this.overlap = overlap;
    }

    /**
     * Turn the sections of one filing into chunks.
     *
     * <ul>
     *   <li>Each chunk is at most {@code size} characters and never mixes two sections.</li>
     *   <li>A chunk starts about {@code overlap} characters before the previous one ended.</li>
     *   <li>Cut at whitespace so words stay whole.</li>
     *   <li>Metadata on every chunk: all keys in {@link com.mayurborse.filingsrag.filing.MetadataKeys}.
     *       chunk_index counts 0, 1, 2, ... across the whole filing.</li>
     *   <li>The id is {@link #chunkId(String, int)} of the source file and chunk_index.</li>
     * </ul>
     */
    public List<Document> chunk(List<TenKSection> sections, FilingMetadata metadata) {
        // TODO Exercise 1
        throw new UnsupportedOperationException("TODO Exercise 1: FilingChunker.chunk");
    }

    /**
     * A UUID string that depends only on source and index, so a re-ingest overwrites the same rows
     * instead of adding new ones. Hint: UUID.nameUUIDFromBytes.
     */
    public static String chunkId(String source, int index) {
        // TODO Exercise 1
        throw new UnsupportedOperationException("TODO Exercise 1: FilingChunker.chunkId");
    }
}
