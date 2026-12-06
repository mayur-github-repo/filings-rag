package com.mayurborse.filingsrag.filing;

/** Metadata keys stored with every chunk. Use these constants instead of string literals. */
public final class MetadataKeys {

    /** Ticker, for example "AAPL". The retrieval filter uses this key. */
    public static final String COMPANY = "company";
    public static final String COMPANY_NAME = "company_name";
    public static final String FORM = "form";
    public static final String FISCAL_YEAR = "fiscal_year";
    /** 10-K section, for example "Item 1A. Risk Factors". */
    public static final String SECTION = "section";
    /** Position of the chunk inside the whole filing: 0, 1, 2, ... */
    public static final String CHUNK_INDEX = "chunk_index";
    /** File name the chunk came from. Used to delete old chunks before a re-ingest. */
    public static final String SOURCE = "source";

    private MetadataKeys() {
    }
}
