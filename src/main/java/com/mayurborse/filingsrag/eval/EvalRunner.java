package com.mayurborse.filingsrag.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.rag.AnswerService;
import com.mayurborse.filingsrag.rag.AskResponse;
import com.mayurborse.filingsrag.rag.IngestionService;
import com.mayurborse.filingsrag.rag.RetrievalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Runs every question in eval/questions.json through retrieval and the chat model, scores the
 * results with {@link EvalScorer}, prints the report and saves it under eval/results/.
 *
 * <p>Start it with the "eval" profile (see LAB.md, exercise 5). Given code.
 */
@Component
@Profile("eval")
public class EvalRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(EvalRunner.class);

    private final RetrievalService retrieval;
    private final AnswerService answers;
    private final IngestionService ingestion;
    private final EvalScorer scorer;
    private final ObjectMapper objectMapper;
    private final RagProperties properties;
    private final Environment env;
    private final Path questionsFile;
    private final boolean reingest;

    public EvalRunner(RetrievalService retrieval, AnswerService answers, IngestionService ingestion,
                      EvalScorer scorer, ObjectMapper objectMapper, RagProperties properties, Environment env,
                      @Value("${rag.eval.questions:eval/questions.json}") String questionsFile,
                      @Value("${rag.eval.reingest:false}") boolean reingest) {
        this.retrieval = retrieval;
        this.answers = answers;
        this.ingestion = ingestion;
        this.scorer = scorer;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.env = env;
        this.questionsFile = Path.of(questionsFile);
        this.reingest = reingest;
    }

    @Override
    public void run(String... args) throws IOException {
        if (reingest) {
            log.info("Re-ingesting samples with chunk size {} and overlap {}",
                    properties.chunking().size(), properties.chunking().overlap());
            ingestion.ingestSamples(List.of());
        }

        List<EvalQuestion> questions = loadQuestions(objectMapper, questionsFile);
        List<QuestionScore> scores = new ArrayList<>();
        for (EvalQuestion q : questions) {
            List<Document> retrieved = retrieval.retrieve(q.question(), q.company(), null);
            AskResponse response = answers.ask(q.question(), q.company(), null);
            QuestionScore score = scorer.score(q, retrieved, response);
            log.info("{}: retrieval={} answer={}", q.id(), score.retrievalHit() ? "hit" : "miss",
                    score.answerHit() ? "hit" : "miss");
            scores.add(score);
        }

        String markdown = scorer.report(scores).toMarkdown(settings());
        System.out.println(markdown);
        Path out = Path.of("eval", "results",
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, markdown);
        log.info("Saved {}", out.toAbsolutePath());
    }

    public static List<EvalQuestion> loadQuestions(ObjectMapper objectMapper, Path file) {
        try {
            return objectMapper.readValue(file.toFile(), new TypeReference<List<EvalQuestion>>() { });
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file.toAbsolutePath(), e);
        }
    }

    private Map<String, String> settings() {
        Map<String, String> s = new LinkedHashMap<>();
        s.put("chat provider", env.getProperty("spring.ai.model.chat", "?"));
        s.put("embedding provider", env.getProperty("spring.ai.model.embedding", "?"));
        s.put("ollama chat model", env.getProperty("spring.ai.ollama.chat.options.model", "-"));
        s.put("ollama embedding model", env.getProperty("spring.ai.ollama.embedding.options.model", "-"));
        s.put("chunk size / overlap", properties.chunking().size() + " / " + properties.chunking().overlap());
        s.put("top-k", String.valueOf(properties.retrieval().topK()));
        s.put("similarity threshold", String.valueOf(properties.retrieval().similarityThreshold()));
        s.put("re-ingested", String.valueOf(reingest));
        return s;
    }
}
