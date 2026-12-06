package com.mayurborse.filingsrag.api;

import java.util.List;

/** Body of POST /ingest. Leave tickers empty (or send no body) to ingest every filing in the manifest. */
public record IngestRequest(List<String> tickers) {
}
