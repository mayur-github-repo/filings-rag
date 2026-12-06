package com.mayurborse.filingsrag.api;

import java.util.List;
import java.util.Map;

import com.mayurborse.filingsrag.filing.ManifestEntry;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.rag.AnswerService;
import com.mayurborse.filingsrag.rag.AskResponse;
import com.mayurborse.filingsrag.rag.IngestResult;
import com.mayurborse.filingsrag.rag.IngestionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RagController {

    private final IngestionService ingestion;
    private final AnswerService answers;
    private final SampleRepository samples;

    public RagController(IngestionService ingestion, AnswerService answers, SampleRepository samples) {
        this.ingestion = ingestion;
        this.answers = answers;
        this.samples = samples;
    }

    /** Filings listed in samples/manifest.json. */
    @GetMapping("/filings")
    public List<ManifestEntry> filings() {
        return samples.manifest();
    }

    /** Chunk, embed and store filings from samples/. */
    @PostMapping("/ingest")
    public Map<String, List<IngestResult>> ingest(@RequestBody(required = false) IngestRequest request) {
        List<String> tickers = request == null || request.tickers() == null ? List.of() : request.tickers();
        return Map.of("ingested", ingestion.ingestSamples(tickers));
    }

    /** Answer a question from the stored chunks, with citations. */
    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return answers.ask(request.question(), request.company(), request.topK());
    }

    /** The exercise stubs throw this until you implement them. */
    @ExceptionHandler(UnsupportedOperationException.class)
    public ProblemDetail notImplemented(UnsupportedOperationException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_IMPLEMENTED, e.getMessage());
        problem.setTitle("Exercise not done yet");
        return problem;
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ProblemDetail badRequest(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
