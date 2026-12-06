package com.mayurborse.filingsrag.filing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Splits the plain text of a 10-K into its standard items (Item 1, 1A, 1B, 1C, 2, ... 16).
 *
 * <p>A 10-K names every item several times: in the table of contents near the top, as the real
 * heading, and in some filings (Microsoft's, for example) as a running page header such as a bare
 * "Item 7" line at the top of every page. This splitter prefers lines that carry a title after the
 * item number ("Item 7. Management's Discussion ...") and keeps the last such line for each item,
 * which is the real heading. If an item has no titled line, the last bare line is used.
 *
 * <p>Given code: you do not need to change it for the exercises.
 */
@Component
public class TenKSectionSplitter {

    private static final Pattern ITEM_HEADING = Pattern.compile(
            "(?im)^[ \\t]*item[ \\t\\u00a0]+(\\d{1,2}[A-C]?)[ \\t]*[.:\\u2014\\u2013-]?(?=[ \\t]|$)[ \\t]*(.*)$");

    private static final Map<String, String> TITLES = new LinkedHashMap<>();

    static {
        TITLES.put("1", "Business");
        TITLES.put("1A", "Risk Factors");
        TITLES.put("1B", "Unresolved Staff Comments");
        TITLES.put("1C", "Cybersecurity");
        TITLES.put("2", "Properties");
        TITLES.put("3", "Legal Proceedings");
        TITLES.put("4", "Mine Safety Disclosures");
        TITLES.put("5", "Market for Registrant's Common Equity, Related Stockholder Matters and Issuer Purchases of Equity Securities");
        TITLES.put("6", "[Reserved]");
        TITLES.put("7", "Management's Discussion and Analysis of Financial Condition and Results of Operations");
        TITLES.put("7A", "Quantitative and Qualitative Disclosures About Market Risk");
        TITLES.put("8", "Financial Statements and Supplementary Data");
        TITLES.put("9", "Changes in and Disagreements with Accountants on Accounting and Financial Disclosure");
        TITLES.put("9A", "Controls and Procedures");
        TITLES.put("9B", "Other Information");
        TITLES.put("9C", "Disclosure Regarding Foreign Jurisdictions that Prevent Inspections");
        TITLES.put("10", "Directors, Executive Officers and Corporate Governance");
        TITLES.put("11", "Executive Compensation");
        TITLES.put("12", "Security Ownership of Certain Beneficial Owners and Management and Related Stockholder Matters");
        TITLES.put("13", "Certain Relationships and Related Transactions, and Director Independence");
        TITLES.put("14", "Principal Accountant Fees and Services");
        TITLES.put("15", "Exhibit and Financial Statement Schedules");
        TITLES.put("16", "Form 10-K Summary");
    }

    /** Full section title for an item number, for example "1A" gives "Item 1A. Risk Factors". */
    public static String titleOf(String item) {
        String name = TITLES.get(item.toUpperCase());
        return name == null ? "Item " + item.toUpperCase() : "Item " + item.toUpperCase() + ". " + name;
    }

    public List<TenKSection> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        Map<String, Integer> lastTitled = new LinkedHashMap<>();
        Map<String, Integer> lastBare = new LinkedHashMap<>();
        Matcher m = ITEM_HEADING.matcher(text);
        while (m.find()) {
            String item = m.group(1).toUpperCase();
            if (!TITLES.containsKey(item)) {
                continue;
            }
            boolean titled = m.group(2).chars().anyMatch(Character::isLetter);
            (titled ? lastTitled : lastBare).put(item, m.start());
        }
        Map<String, Integer> lastHeading = new LinkedHashMap<>(lastBare);
        lastHeading.putAll(lastTitled);

        List<Map.Entry<String, Integer>> headings = new ArrayList<>(lastHeading.entrySet());
        headings.sort(Map.Entry.comparingByValue(Comparator.naturalOrder()));

        List<TenKSection> sections = new ArrayList<>();
        int firstStart = headings.isEmpty() ? text.length() : headings.get(0).getValue();
        addIfNotBlank(sections, "COVER", "Cover and Table of Contents", text.substring(0, firstStart));

        for (int i = 0; i < headings.size(); i++) {
            String item = headings.get(i).getKey();
            int start = headings.get(i).getValue();
            int end = i + 1 < headings.size() ? headings.get(i + 1).getValue() : text.length();
            addIfNotBlank(sections, item, titleOf(item), text.substring(start, end));
        }
        return sections;
    }

    private static void addIfNotBlank(List<TenKSection> sections, String item, String title, String text) {
        String trimmed = text.strip();
        if (!trimmed.isEmpty()) {
            sections.add(new TenKSection(item, title, trimmed));
        }
    }
}
