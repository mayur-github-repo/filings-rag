package com.mayurborse.filingsrag.filing;

import java.util.List;

import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TenKSectionSplitterTest {

    private final TenKSectionSplitter splitter = new TenKSectionSplitter();

    @Test
    void splitsAtTheRealHeadingsNotTheTableOfContents() {
        List<TenKSection> sections = splitter.split(TestFilings.acmeText());

        assertThat(sections).extracting(TenKSection::item).containsExactly("COVER", "1", "1A", "7");
        assertThat(sections.get(1).title()).isEqualTo("Item 1. Business");
        assertThat(sections.get(1).text()).contains("4,200 full-time employees").doesNotContain("risk0001");
        assertThat(sections.get(0).text()).contains("TABLE OF CONTENTS");
    }

    @Test
    void ignoresBarePageHeaders() {
        String text = """
                Item 7.
                Management's Discussion
                Item 7
                ITEM 7. MANAGEMENT'S DISCUSSION AND ANALYSIS
                Revenue grew.
                Item 7
                More discussion on the next page.
                Item 8. Financial Statements and Supplementary Data
                Balance sheet.
                """;

        List<TenKSection> sections = splitter.split(text);

        TenKSection mdna = sections.stream().filter(s -> s.item().equals("7")).findFirst().orElseThrow();
        assertThat(mdna.text()).startsWith("ITEM 7. MANAGEMENT'S").contains("Revenue grew.", "next page");
        assertThat(sections).extracting(TenKSection::item).containsExactly("COVER", "7", "8");
    }

    @Test
    void textWithoutItemsIsOneCoverSection() {
        assertThat(splitter.split("Just a letter to shareholders.")).singleElement()
                .extracting(TenKSection::item).isEqualTo("COVER");
        assertThat(splitter.split("  ")).isEmpty();
    }
}
