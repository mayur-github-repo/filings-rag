# filings-rag guide: how it works

This guide explains the filings-rag service from the ground up: what retrieval-augmented
generation (RAG) is, how to set up and run the project, and how each step of the pipeline works,
with the design trade-offs and the tests that cover it. The service reads SEC 10-K annual reports
from Apple, Microsoft and NVIDIA and answers questions such as "How many employees did Apple
have?" with the paragraphs it used as evidence.

## What RAG is

A chat model only knows what was in its training data, and it has no idea what is in a document
you care about today. Ask it how many people Microsoft employed on June 30, 2026 and it will either
refuse or make up a plausible number. Retrieval-augmented generation fixes this in two steps.
First, search your own documents for the passages that answer the question. Second, put those
passages into the prompt and tell the model to answer only from them, citing which passage each
fact came from. The model does the reading and the writing; your code decides what it reads.

The search step uses embeddings. An embedding model turns a piece of text into a fixed-length list
of numbers (768 numbers for `nomic-embed-text`) so that texts with similar meaning end up close
together. You split each filing into chunks, embed every chunk once, and store the vectors in a
database that can find the nearest vectors to a query. Here that database is PostgreSQL with the
pgvector extension, which adds a `vector` column type and distance operators such as `<=>` (cosine
distance). At question time you embed the question, fetch the closest chunks, and hand them to the
chat model. Everything else in this lab (chunk size, overlap, top-k, similarity thresholds,
prompts, evaluation) is about making those two steps work well.

```
 10-K HTML ──► text ──► sections ──► chunks ──► embeddings ──► pgvector
                                    (step 1)     (step 2)

 question ──► embedding ──► top-k similar chunks ──► prompt ──► chat model ──► answer + [n] citations
                          (step 3, filter by company)  (step 4)

 10 questions with known facts ──► hit rates ──► change a setting, run again, compare   (step 5)
```

## Versions

| Piece | Version | Notes |
|---|---|---|
| Java | 21 | |
| Spring Boot | 3.5.16 | |
| Spring AI | 1.1.8 | Newest Spring AI line for Spring Boot 3. Spring AI 2.x exists but needs Spring Boot 4. |
| Gradle | 8.14.8 (wrapper) | Use `./gradlew`, not a system `gradle`. |
| PostgreSQL + pgvector | 17 + 0.8 | Docker image `pgvector/pgvector:pg17` |
| Ollama models | `nomic-embed-text`, `llama3.2` (3B) | About 2.3 GB of downloads in total |

## Setup

### 1. Java 21

```bash
java -version
```

It should print 21. If not, install it with `brew install --cask temurin@21`, or with SDKMAN:
`sdk install java 21.0.9-tem`.

### 2. Docker Desktop

Install Docker Desktop from https://www.docker.com/products/docker-desktop/ (or
`brew install --cask docker`), start it once, and check:

```bash
docker compose version
```

### 3. Ollama and the two models

```bash
brew install ollama
```

```bash
brew services start ollama
```

```bash
ollama pull nomic-embed-text
```

```bash
ollama pull llama3.2
```

Check that it answers: `curl http://localhost:11434/api/version`. Ollama runs natively on the Mac
so it can use the GPU; running it inside Docker on a Mac is much slower.

### 4. Download the 10-K filings

SEC requires every client to send a User-Agent with a contact email. The script reads it from an
environment variable, so your email never ends up in the code:

```bash
export SEC_USER_AGENT="filings-rag-lab your-email@example.com"
```

```bash
python3 scripts/download_samples.py
```

This saves three HTML files (Apple, Microsoft and NVIDIA, fiscal 2026) and `samples/manifest.json`
into `samples/`. The exact filings are pinned in `scripts/pinned-filings.json`, because the eval
questions were written against them. `--latest AAPL TSLA` downloads the newest 10-K of any tickers
instead.

### 5. Start PostgreSQL + pgvector

```bash
docker compose up -d
```

The container publishes port 5433, not 5432, so it does not clash with a local PostgreSQL. Check
the extension:

```bash
docker compose exec postgres psql -U rag -d filings -c "CREATE EXTENSION IF NOT EXISTS vector; SELECT '[1,2,3]'::vector <=> '[1,2,4]'::vector;"
```

Spring AI creates the `filing_chunks` table and its HNSW index on first start
(`spring.ai.vectorstore.pgvector.initialize-schema: true`).

### 6. Run the tests

```bash
./gradlew test
```

All 60 tests should pass. Each pipeline step has its own JUnit tag, so one step can be run alone:

```bash
./gradlew test -Pex=ex1
```

The step tests do not need Ollama or Postgres. They use an in-memory `SimpleVectorStore`, a stub
embedding model (`HashingEmbeddingModel`, a bag-of-words hash) and a fake chat model that records
the prompt. `PgVectorIntegrationTest` starts its own pgvector container with Testcontainers, so
Docker must be running for it (it is skipped otherwise). `LiveOllamaTest` calls the real models and
only runs with `./gradlew test -Plive`.

### 7. Run the app

```bash
./gradlew bootRun
```

Open http://localhost:8080, press "Ingest samples", then ask a question. Or use curl:

```bash
curl -s -X POST localhost:8080/ingest -H 'Content-Type: application/json' -d '{}'
```

```bash
curl -s -X POST localhost:8080/ask -H 'Content-Type: application/json' -d '{"question":"Where is Microsoft headquartered?","company":"MSFT"}'
```

## Project map

| File | What it does |
|---|---|
| `filing/FilingTextExtractor` | HTML to plain text with jsoup; drops the hidden inline XBRL data |
| `filing/TenKSectionSplitter` | finds "Item 1A. Risk Factors" and the other 10-K headings |
| `filing/SampleRepository`, `ManifestEntry`, `FilingMetadata`, `MetadataKeys` | reads `samples/`, names the metadata keys |
| `rag/FilingChunker` | step 1: overlapping chunks with metadata |
| `rag/IngestionService` | step 2: embed and store, replacing older chunks |
| `rag/RetrievalService` | step 3: top-k search with a company filter |
| `rag/AnswerService`, `resources/prompts/*.st` | step 4: prompt, chat call, citations, "I don't know" |
| `eval/EvalScorer`, `EvalRunner`, `EvalReport`, `eval/questions.json` | step 5: hit rates for 10 questions |
| `api/RagController`, `static/index.html` | `GET /filings`, `POST /ingest`, `POST /ask` and a demo page |
| `resources/application*.yml`, `docker-compose.yml` | configuration and the database |

All Java code is under `src/main/java/com/mayurborse/filingsrag/`. Tests mirror it under
`src/test/java/`.

## Step 1: chunking

**What it does.** `FilingChunker` splits each 10-K section into overlapping chunks of at most
`rag.chunking.size` characters (default 1200, overlap 200) and tags every chunk with metadata.

**Files.** `rag/FilingChunker.java`. Tests: `rag/FilingChunkerTest.java` (tag `ex1`).

**Behavior the tests check.**

- Settings that cannot work (size 0, negative overlap, overlap >= size) throw
  `IllegalArgumentException` in the constructor.
- No chunk is longer than `size`, no chunk mixes two sections, no word is lost, and no word is cut
  in half.
- Each chunk starts with text from the end of the previous one (the overlap).
- Every chunk is a Spring AI `Document` with all seven keys of `MetadataKeys`: company (ticker),
  company_name, form, fiscal_year, section (the `TenKSection.title()`), chunk_index (0, 1, 2, ...
  across the whole filing) and source.
- The `Document` id is `chunkId(source, chunkIndex)`, a UUID that is the same on every run.

**How it works.**

- It walks the sections in order with one running counter for chunk_index.
- Inside a section it uses a sliding window. `end = start + size`, then `end` moves back to the last
  whitespace (but not before `start + size / 2`) so the cut falls between words. The next window
  starts at `end - overlap`, moved forward to the start of a word, and always after the previous
  start, so a long run of text without spaces cannot loop forever.
- Ids come from `UUID.nameUUIDFromBytes((source + "#" + index).getBytes(UTF_8))`. pgvector's id
  column is a `uuid`, and a stable id means a re-ingest overwrites rows instead of adding copies.
- Spring AI has its own `TokenTextSplitter`, which splits by tokens (default 800) instead of
  characters. It has no overlap setting and knows nothing about 10-K sections, which is why this
  project has its own chunker.

**Chunk size trade-off.** Small chunks (300 to 500 characters) give sharp, precise matches, but a
fact and the sentence that explains it can land in different chunks, and a table row can lose its
header. Large chunks (2000+) keep context together, but each embedding averages over more topics,
so matches get fuzzier and every chunk costs more prompt space. Overlap is cheap insurance against
cutting a sentence in half; 10 to 20 percent of the size is common. Step 5 shows the effect on real
numbers.

**Run.** `./gradlew test -Pex=ex1`

**Question to think about.** Why must the chunk id be the same on every run? What would happen to
the `filing_chunks` table with `UUID.randomUUID()` if the same filing were ingested twice?

## Step 2: ingestion

**What it does.** `IngestionService.ingest` embeds the chunks of one filing and stores them in the
vector store, replacing anything stored earlier for the same file.

**Files.** `rag/IngestionService.java`. Tests: `rag/IngestionServiceTest.java` (tag `ex2`) and
`rag/PgVectorIntegrationTest.java` (tag `ex3`, real pgvector).

**Behavior the tests check.**

- After `ingest`, the store holds exactly one entry per chunk, with metadata.
- Chunks are added in batches of at most `rag.ingest.batch-size` (default 32).
- Ingesting the same filing twice does not create duplicates.
- Re-ingesting with bigger chunks (so fewer of them) leaves no old chunks behind.
- Re-ingesting one company does not touch another company's chunks.
- The returned `IngestResult` has the ticker, source, number of sections and number of chunks.

**How it works.**

- `TenKSectionSplitter` gives the sections and `FilingChunker` the chunks.
- Old rows go first: `vectorStore.delete(new FilterExpressionBuilder().eq(MetadataKeys.SOURCE, source).build())`.
  In pgvector this becomes a JSONPath condition on the `metadata` jsonb column.
- Then `vectorStore.add(batch)` for each slice of `batchSize` chunks. The vector store calls the
  embedding model itself and writes rows with `INSERT ... ON CONFLICT (id) DO UPDATE`. A full 10-K
  is 250 to 450 chunks, and progress is logged per batch.

To look at the stored rows:

```bash
docker compose exec postgres psql -U rag -d filings -c "SELECT metadata->>'section', left(content, 60) FROM filing_chunks LIMIT 5;"
```

**Run.** `./gradlew test -Pex=ex2`

**Question to think about.** Stable ids alone would make "reIngestWithBiggerChunksRemovesTheOldSmallerChunks"
pass if the second run produced more chunks than the first. Why does it fail without the delete
when the second run produces fewer?

## Step 3: retrieval

**What it does.** `RetrievalService.retrieve` finds the top-k chunks closest to a question,
optionally only from one company, and drops chunks below a similarity threshold.

**Files.** `rag/RetrievalService.java`. Tests: `rag/RetrievalServiceTest.java` and
`rag/PgVectorIntegrationTest.java` (tag `ex3`).

**Behavior the tests check.**

- The best match comes first.
- `topK` from the caller wins; when it is null, `rag.retrieval.top-k` (default 5) applies.
- `rag.retrieval.similarity-threshold` (default 0.45) is applied, so an unrelated question returns
  nothing.
- The company filter accepts any case and stray spaces (" glbx " finds GLBX), and a blank company
  means no filter.
- A blank or null question throws `IllegalArgumentException`.

**How it works.**

- `SearchRequest.builder().query(q).topK(k).similarityThreshold(t).filterExpression(expr).build()`,
  then `vectorStore.similaritySearch(request)`.
- The filter is `new FilterExpressionBuilder().eq(MetadataKeys.COMPANY, ticker).build()`. A text
  form also exists: `.filterExpression("company == 'AAPL'")`.
- Each returned `Document` has `getScore()`. For cosine distance that is `1 - distance`, so higher
  is better.
- Under the hood, `PgVectorStore` runs roughly
  `SELECT *, embedding <=> ? AS distance FROM filing_chunks WHERE embedding <=> ? < ? AND metadata::jsonb @@ '$.company == "AAPL"'::jsonpath ORDER BY distance LIMIT ?`.
  `<=>` is cosine distance, `<->` is Euclidean distance and `<#>` is negative inner product.
  `rawSqlWithTheCosineDistanceOperator` in `PgVectorIntegrationTest` runs the operator directly.
- The HNSW index makes the search approximate but fast. With a few thousand rows the difference
  from an exact scan is not noticeable.

**Run.** `./gradlew test -Pex=ex3`

**Question to think about.** What happens to "I don't know" answers with a threshold of 0.0? And
to correct answers at 0.8? Try both with `RAG_RETRIEVAL_SIMILARITYTHRESHOLD=0.8 ./gradlew bootRun`
(Spring maps the variable to `rag.retrieval.similarity-threshold`; drop the dash instead of
replacing it with `_`).

## Step 4: prompt and answer

**What it does.** `AnswerService.ask` calls the chat model with the retrieved chunks and returns
the answer with citations, or "I don't know" when retrieval finds nothing.

**Files.** `rag/AnswerService.java`, `src/main/resources/prompts/system.st` and `user.st`. Tests:
`rag/AnswerServiceTest.java` (tag `ex4`) and `live/LiveOllamaTest.java` (real models).

**Behavior the tests check.**

- No chunks: the answer is `AnswerService.I_DONT_KNOW` with no citations, and the model is not
  called.
- The user message holds the question and the chunks numbered `[1]`, `[2]`, ... in retrieval
  order, each labelled with company name and section.
- The system message tells the model to answer only from the chunks, how to cite (`[2]`), and to
  say "I don't know" otherwise.
- The answer comes back trimmed.
- Citations: none when the answer starts with "I don't know". Otherwise the chunks the answer
  points to with `[n]` or `[n, m]`, ignoring numbers that match no chunk. If the answer has no
  usable marker, every retrieved chunk is cited.

**How it works.**

- `ChatClient` is built once from the auto-configured `ChatClient.Builder`.
- `chatClient.prompt().system(systemPrompt).user(u -> u.text(userTemplate).param("question", q).param("context", ctx)).call().content()`.
  The templates use `{name}` placeholders (StringTemplate syntax).
- The regex `\[(\d+(?:\s*,\s*\d+)*)]` finds `[2]` and `[1, 3]`.
- Spring AI also has a ready-made `QuestionAnswerAdvisor` (dependency
  `org.springframework.ai:spring-ai-advisors-vector-store`) that does retrieval and prompt stuffing
  in one advisor. The hand-written version here shows each step and gives control over citations.
- Small local models do not always follow instructions. In a real run llama3.2 answered "Microsoft
  is headquartered in Redmond, Washington [12]" with only three chunks in the prompt. That is why
  the out-of-range rule exists.

**Run.** `./gradlew test -Pex=ex4`. Then with the real models: `./gradlew test -Plive`.

**Question to think about.** Why return "I don't know" in code when retrieval is empty, instead of
sending an empty context and trusting the prompt?

## Step 5: evaluation

**What it does.** The eval measures answer quality with numbers, so a change to chunking,
retrieval or the prompt can be shown to make answers better or worse.

**Files.** `eval/EvalScorer.java`, `eval/EvalRunner.java`, `eval/EvalReport.java` and
`eval/questions.json`. Tests: `eval/EvalScorerTest.java` and `eval/QuestionSetTest.java` (tag
`ex5`).

**Behavior the tests check.**

- `containsFact` ignores case, extra spaces, thousands separators ("167000" matches "167,000"),
  `&` versus "and", and curly versus straight apostrophes. A null text contains nothing.
- `score`: a normal question is a retrieval hit when the retrieved chunks together contain every
  expected fact, and an answer hit when the answer does. An "I don't know" question
  (`expectIdk: true`) is a retrieval hit when nothing was retrieved, and an answer hit when the
  answer starts with "I don't know".
- `report` counts the hits into an `EvalReport`.
- `eval/questions.json` has 10 questions with unique ids, covers AAPL, MSFT and NVDA, and has one
  unanswerable question (Tesla, which is not ingested). Every expected fact appears in the
  downloaded filing; the test checks this when `samples/` is present.

**Reading the numbers.** Retrieval hit rate says whether the right chunk reached the model. Answer
hit rate says whether the model used it. When the first is high and the second low, work on the
prompt; when both are low, work on chunking and retrieval.

**Run.** `./gradlew test -Pex=ex5`. Then the real eval (needs Docker and Ollama):

```bash
./gradlew eval -Preingest
```

It re-ingests the filings, asks every question, prints the report and saves it to
`eval/results/<time>.md`. Leave out `-Preingest` when only the prompt or retrieval settings
changed. Any setting can be overridden with an environment variable:

```bash
RAG_CHUNKING_SIZE=600 RAG_CHUNKING_OVERLAP=100 ./gradlew eval -Preingest
```

**Results.** Runs on 2026-12-07 with `nomic-embed-text` and `llama3.2`:

| Chunk size / overlap | Retrieval hit rate | Answer hit rate |
|---|---|---|
| 1200 / 200 (default) | 10/10 | 9/10 |
| 600 / 100 | 8/10 | 8/10 |

At 1200 characters the one miss was the iPhone net sales question: the right chunk was retrieved,
but llama3.2 described the trend instead of quoting the number. At 600 characters Apple's
employee count and NVIDIA's revenue table no longer landed in the top 5.

**Experiments to try.** Change one thing at a time and keep the report files:

1. Chunk size 400, 800, 1200, 2000.
2. top-k 3, 5, 8.
3. Similarity threshold 0.3, 0.45, 0.6.
4. Prompt wording, for example "quote numbers exactly as written".
5. Prefix each chunk's text with "Apple Inc. 10-K 2026, Item 1A. Risk Factors:" before embedding.
   This is often called contextual chunking, and it helps when a chunk never names the company.
6. A bigger chat model (`OLLAMA_CHAT_MODEL=llama3.1:8b`, after `ollama pull llama3.1:8b`).

**Question to think about.** Why is a 10-question set too small to claim that a change from 9/10
to 10/10 is an improvement, and what would make the claim stronger?

Short answers to the five questions are in [docs/answers.md](docs/answers.md).

## Other model providers

Ollama is the default. Every provider starter is on the classpath and a Spring profile picks one:

| Profile | Chat | Embeddings | Needs |
|---|---|---|---|
| (none) | Ollama `llama3.2` | Ollama `nomic-embed-text` (768) | Ollama running |
| `openai` | OpenAI | OpenAI `text-embedding-3-small` (1536), own table `filing_chunks_openai` | `OPENAI_API_KEY` |
| `anthropic` | Claude | Ollama `nomic-embed-text` (Anthropic has no embedding model) | `ANTHROPIC_API_KEY`, Ollama |

```bash
ANTHROPIC_API_KEY=... SPRING_PROFILES_ACTIVE=anthropic ./gradlew bootRun
```

The model names are in `application-openai.yml` and `application-anthropic.yml` and can be
overridden with `OPENAI_CHAT_MODEL` or `ANTHROPIC_CHAT_MODEL`. Check them against the provider's
current model list. An embedding model with a different vector size needs its own table (or
`docker compose down -v` to start over), because the `vector(768)` column cannot hold 1536 numbers.

## Troubleshooting

- `Connection refused` on port 5433: run `docker compose up -d` and wait for `docker compose ps`
  to show `healthy`.
- `Connection refused` on port 11434: Ollama is not running (`brew services start ollama`).
- `model "llama3.2" not found`: `ollama pull llama3.2`. The app also pulls missing models on start
  (`spring.ai.ollama.init.pull-model-strategy: when_missing`), which makes the first start slow.
- `expected 768 dimensions, not 1536` (or the reverse): the embedding model changed but the table
  did not. See "Other model providers".
- `PgVectorIntegrationTest` is skipped: Docker is not running.

## Ideas for next steps

- Connect it to `sec-edgar-mcp`: fetch filings through the MCP server instead of the Python script,
  or expose `/ask` as an MCP tool so Claude can call it.
- Hybrid search: combine pgvector similarity with PostgreSQL full-text search (`tsvector`), which
  helps with exact numbers and names.
- Swap the hand-written retrieval and prompt for Spring AI's `QuestionAnswerAdvisor` and compare the
  eval numbers.
