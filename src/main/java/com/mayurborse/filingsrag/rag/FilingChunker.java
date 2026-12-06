package com.mayurborse.filingsrag.rag;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingMetadata;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.filing.TenKSection;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Exercise 1: split each 10-K section into overlapping chunks and tag every chunk with metadata.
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
        if (size <= 0) {
            throw new IllegalArgumentException("chunk size must be positive, got " + size);
        }
        if (overlap < 0 || overlap >= size) {
            throw new IllegalArgumentException("overlap must be >= 0 and smaller than size, got " + overlap);
        }
        this.size = size;
        this.overlap = overlap;
    }

    public List<Document> chunk(List<TenKSection> sections, FilingMetadata metadata) {
        List<Document> chunks = new ArrayList<>();
        for (TenKSection section : sections) {
            for (String piece : split(section.text())) {
                int index = chunks.size();
                Map<String, Object> meta = new HashMap<>();
                meta.put(MetadataKeys.COMPANY, metadata.ticker());
                meta.put(MetadataKeys.COMPANY_NAME, metadata.companyName());
                meta.put(MetadataKeys.FORM, metadata.form());
                meta.put(MetadataKeys.FISCAL_YEAR, metadata.fiscalYear());
                meta.put(MetadataKeys.SECTION, section.title());
                meta.put(MetadataKeys.CHUNK_INDEX, index);
                meta.put(MetadataKeys.SOURCE, metadata.source());
                chunks.add(Document.builder()
                        .id(chunkId(metadata.source(), index))
                        .text(piece)
                        .metadata(meta)
                        .build());
            }
        }
        return chunks;
    }

    /** Same source and index always give the same id, so a re-ingest overwrites instead of duplicating. */
    public static String chunkId(String source, int index) {
        return UUID.nameUUIDFromBytes((source + "#" + index).getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Fixed-size windows that end on whitespace and start on a word, each sharing about `overlap` chars. */
    List<String> split(String raw) {
        String text = raw == null ? "" : raw.strip();
        List<String> pieces = new ArrayList<>();
        if (text.isEmpty()) {
            return pieces;
        }
        int length = text.length();
        int start = 0;
        while (start < length) {
            int end = Math.min(start + size, length);
            if (end < length) {
                int cut = lastWhitespace(text, start + size / 2, end);
                if (cut > start) {
                    end = cut;
                }
            }
            String piece = text.substring(start, end).strip();
            if (!piece.isEmpty()) {
                pieces.add(piece);
            }
            if (end >= length) {
                break;
            }
            int next = end - overlap;
            if (next <= start) {
                next = end;
            }
            while (next < end && !Character.isWhitespace(text.charAt(next - 1))) {
                next++;
            }
            while (next < length && Character.isWhitespace(text.charAt(next))) {
                next++;
            }
            start = next;
        }
        return pieces;
    }

    /** Index of the last whitespace char in [from, to], or -1. Cutting there keeps words whole. */
    private static int lastWhitespace(String text, int from, int to) {
        for (int i = Math.min(to, text.length() - 1); i >= Math.max(from, 0); i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
