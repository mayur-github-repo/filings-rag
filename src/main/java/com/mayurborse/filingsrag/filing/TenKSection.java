package com.mayurborse.filingsrag.filing;

/**
 * One part of a 10-K, such as "Item 7. Management's Discussion and Analysis".
 *
 * @param item  item number as printed in the filing, for example "1A". "COVER" for text before Item 1.
 * @param title full section name used as chunk metadata, for example "Item 1A. Risk Factors"
 * @param text  plain text of the section
 */
public record TenKSection(String item, String title, String text) {
}
