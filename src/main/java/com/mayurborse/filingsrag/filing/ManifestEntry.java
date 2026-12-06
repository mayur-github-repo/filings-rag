package com.mayurborse.filingsrag.filing;

/** One row of samples/manifest.json, written by scripts/download_samples.py. */
public record ManifestEntry(
        String ticker,
        String company,
        String form,
        String fiscalYear,
        String filingDate,
        String accessionNumber,
        String url,
        String file) {

    public FilingMetadata toMetadata() {
        return new FilingMetadata(ticker.toUpperCase(), company, form, fiscalYear, file);
    }
}
