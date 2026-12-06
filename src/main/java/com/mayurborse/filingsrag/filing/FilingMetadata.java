package com.mayurborse.filingsrag.filing;

/**
 * Who filed what. Every chunk of a filing carries these values as metadata.
 *
 * @param ticker      stock ticker, upper case, for example "AAPL". Used as the company filter.
 * @param companyName name as SEC lists it, for example "Apple Inc."
 * @param form        SEC form type, for example "10-K"
 * @param fiscalYear  fiscal year the report covers, for example "2026"
 * @param source      file name the text came from, for example "aapl-10k-2026.htm"
 */
public record FilingMetadata(String ticker, String companyName, String form, String fiscalYear, String source) {
}
