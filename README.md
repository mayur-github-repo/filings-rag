# filings-rag

Ask questions about SEC 10-K filings and get answers with the paragraphs they came from.

A retrieval-augmented generation (RAG) service in Java 21, Spring Boot 3.5 and Spring AI 1.1.
Filings are split into chunks, embedded with a local Ollama model and stored in PostgreSQL with
pgvector. Each question is embedded, the closest chunks are fetched (optionally for one company),
and a chat model answers from those chunks with `[n]` citations, or says "I don't know".

```
POST /ingest   {"tickers": ["AAPL"]}                         chunk, embed and store filings from samples/
POST /ask      {"question": "...", "company": "MSFT"}        answer + cited chunks
GET  /filings                                                filings in samples/manifest.json
```

## Run it

Needs Java 21, Docker and Ollama. Full steps in [GUIDE.md](GUIDE.md).

```bash
docker compose up -d
```

```bash
export SEC_USER_AGENT="filings-rag-lab your-email@example.com"
```

```bash
python3 scripts/download_samples.py
```

```bash
./gradlew bootRun
```

Then open http://localhost:8080.

## Tests and eval

```bash
./gradlew test
```

```bash
./gradlew eval -Preingest
```

`./gradlew test` runs offline with a stub embedding model and an in-memory vector store, plus a
pgvector container through Testcontainers when Docker is running. `./gradlew eval` asks the
questions in `eval/questions.json` against the real stack and reports retrieval and answer hit
rates.

## Model providers

Ollama (`nomic-embed-text` and `llama3.2`) is the default. `SPRING_PROFILES_ACTIVE=openai` or
`anthropic` switches the chat model (and, for OpenAI, the embeddings). See GUIDE.md.

## Results

The eval in `eval/questions.json` asks 10 questions with known answers (employee counts, segments,
revenue, one question about a company that is not ingested). With `nomic-embed-text` and
`llama3.2`:

| Chunk size / overlap | Retrieval hit rate | Answer hit rate |
|---|---|---|
| 1200 / 200 (default) | 10/10 | 9/10 |
| 600 / 100 | 8/10 | 8/10 |

[GUIDE.md](GUIDE.md) explains RAG from the start and walks through each step of the pipeline: what
it does, the design trade-offs and the tests that cover it.

## Data

10-K filings come from SEC EDGAR and are not stored in the repo. The download script sends the
User-Agent that SEC requires, read from the `SEC_USER_AGENT` environment variable.
