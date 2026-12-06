package com.mayurborse.filingsrag.rag;

import java.util.List;

/** The answer and the chunks it cites. */
public record AskResponse(String answer, List<Citation> citations) {
}
