package com.mayurborse.filingsrag.rag;

/** What one ingest did: how many sections were found and how many chunks were stored. */
public record IngestResult(String ticker, String source, int sections, int chunks) {
}
