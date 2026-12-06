package com.mayurborse.filingsrag.filing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FilingTextExtractorTest {

    private final FilingTextExtractor extractor = new FilingTextExtractor();

    @Test
    void keepsParagraphsAndTableRowsOnTheirOwnLines() {
        String html = """
                <html><body>
                <div style="display:none"><ix:header>hidden xbrl data</ix:header></div>
                <p>Item 1.&nbsp;Business</p>
                <p>The Company&#8217;s headquarters is in <span>Cupertino</span>.</p>
                <table><tr><td>iPhone</td><td>$ 254,098</td></tr><tr><td>Mac</td><td>$ 33,708</td></tr></table>
                </body></html>
                """;

        String text = extractor.extract(html);

        assertThat(text).doesNotContain("hidden xbrl data");
        assertThat(text.lines()).contains(
                "Item 1. Business",
                "The Company's headquarters is in Cupertino.",
                "iPhone $ 254,098",
                "Mac $ 33,708");
    }
}
