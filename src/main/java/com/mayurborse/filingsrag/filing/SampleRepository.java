package com.mayurborse.filingsrag.filing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mayurborse.filingsrag.config.RagProperties;
import org.springframework.stereotype.Component;

/**
 * Reads the downloaded filings in the samples folder. Given code.
 */
@Component
public class SampleRepository {

    private final Path samplesDir;
    private final ObjectMapper objectMapper;
    private final FilingTextExtractor extractor;

    public SampleRepository(RagProperties properties, ObjectMapper objectMapper, FilingTextExtractor extractor) {
        this.samplesDir = Path.of(properties.samplesDir());
        this.objectMapper = objectMapper;
        this.extractor = extractor;
    }

    public List<ManifestEntry> manifest() {
        Path manifest = samplesDir.resolve("manifest.json");
        if (!Files.exists(manifest)) {
            throw new IllegalStateException("No " + manifest.toAbsolutePath()
                    + ". Run scripts/download_samples.py first (see LAB.md, setup step 4).");
        }
        try {
            return objectMapper.readValue(manifest.toFile(), new TypeReference<List<ManifestEntry>>() { });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Plain text of one filing, ready for the section splitter. */
    public String text(ManifestEntry entry) {
        try {
            return extractor.extract(Files.readString(samplesDir.resolve(entry.file())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
