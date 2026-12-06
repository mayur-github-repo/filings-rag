package com.mayurborse.filingsrag.rag;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.filing.TenKSection;
import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.words;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Exercise 1. Run with: ./gradlew test -Pex=ex1 */
@Tag("ex1")
@DisplayName("Exercise 1: FilingChunker")
class FilingChunkerTest {

    private final FilingChunker chunker = new FilingChunker(300, 60);

    private static TenKSection section(String item, String text) {
        return new TenKSection(item, "Item " + item + ". Test", text);
    }

    @Test
    void emptyOrBlankSectionsGiveNoChunks() {
        assertThat(chunker.chunk(List.of(), ACME)).isEmpty();
        assertThat(chunker.chunk(List.of(section("1", "   \n ")), ACME)).isEmpty();
    }

    @Test
    void shortSectionBecomesOneChunkWithTheSameText() {
        List<Document> chunks = chunker.chunk(List.of(section("2", "Our headquarters is in Mojave.")), ACME);

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).getText()).isEqualTo("Our headquarters is in Mojave.");
    }

    @Test
    void noChunkIsLongerThanTheChunkSize() {
        List<Document> chunks = chunker.chunk(List.of(section("1A", words("risk", 500))), ACME);

        assertThat(chunks).hasSizeGreaterThan(5);
        assertThat(chunks).allSatisfy(c -> assertThat(c.getText().length()).isLessThanOrEqualTo(300));
    }

    @Test
    void chunksEndOnWholeWords() {
        List<Document> chunks = chunker.chunk(List.of(section("1A", words("risk", 500))), ACME);

        // every word is "riskNNNN": 8 characters. A cut in the middle of a word leaves a shorter token.
        assertThat(chunks).allSatisfy(c ->
                assertThat(c.getText().split(" ")).allSatisfy(w -> assertThat(w).hasSize(8)));
    }

    @Test
    void consecutiveChunksOverlap() {
        List<Document> chunks = chunker.chunk(List.of(section("1A", words("risk", 500))), ACME);

        for (int i = 1; i < chunks.size(); i++) {
            String previous = chunks.get(i - 1).getText();
            String firstWordsOfNext = chunks.get(i).getText().substring(0, 26); // about 3 words
            assertThat(previous)
                    .as("chunk %d should start with text from the end of chunk %d", i, i - 1)
                    .contains(firstWordsOfNext);
        }
    }

    @Test
    void overlapIsAboutTheConfiguredSizeNotTheWholeChunk() {
        List<Document> chunks = chunker.chunk(List.of(section("1A", words("risk", 500))), ACME);

        // 500 words of 9 chars (with the space) is 4500 chars. With size 300 and overlap 60 each chunk
        // adds roughly 240 new chars, so expect about 19 chunks. Far more means the window barely moves.
        assertThat(chunks.size()).isBetween(16, 24);
    }

    @Test
    void noWordIsLost() {
        String text = words("risk", 500);
        List<Document> chunks = chunker.chunk(List.of(section("1A", text)), ACME);

        Set<String> seen = chunks.stream()
                .flatMap(c -> Arrays.stream(c.getText().split("\\s+")))
                .collect(Collectors.toSet());
        assertThat(seen).containsAll(Arrays.asList(text.split(" ")));
    }

    @Test
    void chunksNeverMixTwoSections() {
        List<Document> chunks = chunker.chunk(List.of(
                section("1", words("biz", 100)),
                section("1A", words("risk", 100))), ACME);

        assertThat(chunks).allSatisfy(c -> {
            String text = c.getText();
            assertThat(text.contains("biz") && text.contains("risk")).as("chunk mixes sections: %s", text).isFalse();
        });
        assertThat(chunks).filteredOn(c -> c.getText().contains("biz"))
                .allSatisfy(c -> assertThat(c.getMetadata()).containsEntry(MetadataKeys.SECTION, "Item 1. Test"));
        assertThat(chunks).filteredOn(c -> c.getText().contains("risk"))
                .allSatisfy(c -> assertThat(c.getMetadata()).containsEntry(MetadataKeys.SECTION, "Item 1A. Test"));
    }

    @Test
    void everyChunkCarriesTheFilingMetadata() {
        List<Document> chunks = chunker.chunk(List.of(section("7", words("mda", 200))), ACME);

        assertThat(chunks).allSatisfy(c -> assertThat(c.getMetadata())
                .containsEntry(MetadataKeys.COMPANY, "ACME")
                .containsEntry(MetadataKeys.COMPANY_NAME, "Acme Rockets Corp")
                .containsEntry(MetadataKeys.FORM, "10-K")
                .containsEntry(MetadataKeys.FISCAL_YEAR, "2026")
                .containsEntry(MetadataKeys.SECTION, "Item 7. Test")
                .containsEntry(MetadataKeys.SOURCE, "acme-10k-2026.htm")
                .containsKey(MetadataKeys.CHUNK_INDEX));
    }

    @Test
    void chunkIndexCountsAcrossTheWholeFiling() {
        List<Document> chunks = chunker.chunk(List.of(
                section("1", words("biz", 100)),
                section("1A", words("risk", 100))), ACME);

        for (int i = 0; i < chunks.size(); i++) {
            assertThat(chunks.get(i).getMetadata()).containsEntry(MetadataKeys.CHUNK_INDEX, i);
        }
    }

    @Test
    void idsAreUniqueAndStableBetweenRuns() {
        List<TenKSection> sections = List.of(section("1A", words("risk", 300)));
        List<Document> first = chunker.chunk(sections, ACME);
        List<Document> second = chunker.chunk(sections, ACME);

        assertThat(first).extracting(Document::getId).doesNotHaveDuplicates();
        assertThat(second).extracting(Document::getId)
                .containsExactlyElementsOf(first.stream().map(Document::getId).toList());
        assertThat(first.get(3).getId()).isEqualTo(FilingChunker.chunkId("acme-10k-2026.htm", 3));
    }

    @Test
    void chunkIdIsAUuidBuiltFromSourceAndIndex() {
        String id = FilingChunker.chunkId("acme-10k-2026.htm", 0);

        assertThat(java.util.UUID.fromString(id)).isNotNull(); // pgvector's id column is a uuid
        assertThat(id).isEqualTo(FilingChunker.chunkId("acme-10k-2026.htm", 0));
        assertThat(id).isNotEqualTo(FilingChunker.chunkId("acme-10k-2026.htm", 1));
        assertThat(id).isNotEqualTo(FilingChunker.chunkId("glbx-10k-2026.htm", 0));
    }

    @Test
    void rejectsSettingsThatCannotWork() {
        assertThatThrownBy(() -> new FilingChunker(0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FilingChunker(100, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new FilingChunker(100, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsSizeAndOverlapFromProperties() {
        FilingChunker fromConfig = new FilingChunker(TestFilings.properties(300, 60, 32, 5, 0.2));

        assertThat(fromConfig.chunk(List.of(section("1A", words("risk", 500))), ACME))
                .hasSize(chunker.chunk(List.of(section("1A", words("risk", 500))), ACME).size());
    }
}
