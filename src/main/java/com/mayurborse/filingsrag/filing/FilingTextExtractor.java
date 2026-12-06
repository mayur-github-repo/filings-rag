package com.mayurborse.filingsrag.filing;

import java.util.Set;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import org.springframework.stereotype.Component;

/**
 * Turns an EDGAR 10-K HTML document into plain text with one line per paragraph and one line per
 * table row. Hidden inline XBRL data (the ix:header block) is dropped.
 *
 * <p>Given code: you do not need to change it for the exercises.
 */
@Component
public class FilingTextExtractor {

    private static final Set<String> BLOCK_TAGS = Set.of(
            "p", "div", "br", "tr", "li", "ul", "ol", "table", "h1", "h2", "h3", "h4", "h5", "h6",
            "section", "article", "header", "footer", "blockquote", "pre", "hr");

    public String extract(String html) {
        org.jsoup.nodes.Document doc = Jsoup.parse(html);
        doc.select("script, style, head, ix|header, [style~=(?i)display:\\s*none]").remove();

        StringBuilder out = new StringBuilder(html.length() / 4);
        doc.body().traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode text) {
                    out.append(text.text());
                } else if (node instanceof Element el) {
                    if (BLOCK_TAGS.contains(el.normalName())) {
                        out.append('\n');
                    } else if (el.normalName().equals("td") || el.normalName().equals("th")) {
                        out.append(' ');
                    }
                }
            }

            @Override
            public void tail(Node node, int depth) {
                if (node instanceof Element el && BLOCK_TAGS.contains(el.normalName())) {
                    out.append('\n');
                }
            }
        });
        return normalize(out.toString());
    }

    static String normalize(String raw) {
        String text = raw
                .replace('\u00a0', ' ')
                .replace('\u2019', '\'')
                .replace('\u2018', '\'')
                .replace('\u201c', '"')
                .replace('\u201d', '"');
        StringBuilder out = new StringBuilder(text.length());
        int blankLines = 0;
        for (String line : text.split("\n", -1)) {
            String clean = line.replaceAll("[ \\t\\x0B\\f\\r]+", " ").strip();
            if (clean.isEmpty()) {
                blankLines++;
                if (blankLines == 1 && !out.isEmpty()) {
                    out.append('\n');
                }
                continue;
            }
            blankLines = 0;
            out.append(clean).append('\n');
        }
        return out.toString().strip();
    }
}
