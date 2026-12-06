# Answers to the "check yourself" questions

Short answers. Yours may be worded differently and still be right.

## Exercise 1

The vector store writes with `INSERT ... ON CONFLICT (id) DO UPDATE`. With a stable id, the second
ingest of the same filing overwrites the rows it wrote the first time. With `UUID.randomUUID()`
every ingest adds a full new copy, so after two ingests every chunk is in the table twice. Top-k
search then returns the same paragraph twice and wastes prompt space, and the counts in the eval
stop meaning anything.

## Exercise 2

With stable ids alone, the second run overwrites ids 0 to n-1 of the new run. If the new run has
fewer chunks than the old one, the old chunks with higher indexes are never overwritten. They stay
in the table with text cut at the old chunk size, and retrieval can still return them. Deleting by
source before adding removes them.

## Exercise 3

At 0.0 nothing is ever dropped, so retrieval always returns top-k chunks, even for a question the
filings cannot answer. The code path that returns "I don't know" without calling the model never
runs, and the answer depends on the model admitting it does not know. At 0.8 most relevant chunks
also fall below the line (in the runs for this lab, top matches with `nomic-embed-text` scored around 0.6), so many
answerable questions turn into "I don't know".

## Exercise 4

The model is not reliable at refusing. Given an empty context and a question about a real company,
a small model will often answer from its training data, which is exactly the made-up answer RAG is
meant to prevent. Checking in code is free, always correct, and saves a model call.

## Exercise 5

With 10 questions one answer moves the score by 10 points, and a local model at temperature 0 can
still flip an answer between runs or between small prompt changes. A move from 9/10 to 10/10 is
within that noise. To make the claim stronger: use more questions (50 or more), run each setting
several times, report which questions changed and why, and keep the retrieval and answer hit
rates separate so you know which step improved.
