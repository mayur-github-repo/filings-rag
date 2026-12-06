package com.mayurborse.filingsrag.live;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.mayurborse.filingsrag.rag.AnswerService;
import com.mayurborse.filingsrag.rag.AskResponse;
import com.mayurborse.filingsrag.rag.IngestionService;
import com.mayurborse.filingsrag.support.TestFilings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.GLOBEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The whole pipeline with the real models: Ollama (nomic-embed-text + llama3.2) and pgvector in a
 * throwaway container. Slow, so it only runs when asked:  ./gradlew test -Plive
 */
@Tag("live")
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class LiveOllamaTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @Autowired
    IngestionService ingestion;
    @Autowired
    AnswerService answers;

    @BeforeAll
    static void ollamaIsRunning() {
        boolean up;
        try {
            HttpResponse<String> r = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://localhost:11434/api/version"))
                            .timeout(Duration.ofSeconds(2)).build(),
                    HttpResponse.BodyHandlers.ofString());
            up = r.statusCode() == 200;
        } catch (Exception e) {
            up = false;
        }
        assumeTrue(up, "Ollama is not running on localhost:11434");
    }

    @Test
    void answersFromTheFilingWithCitations() {
        ingestion.ingest(TestFilings.acmeText(), ACME);
        ingestion.ingest(TestFilings.globexText(), GLOBEX);

        AskResponse response = answers.ask("How many full-time employees does Acme have?", "ACME", null);
        System.out.println("ANSWER: " + response.answer());

        assertThat(response.answer()).contains("4,200");
        assertThat(response.citations()).isNotEmpty();
        assertThat(response.citations()).allSatisfy(c -> assertThat(c.company()).isEqualTo("ACME"));
    }

    @Test
    void companyWithNoFilingGetsIDontKnow() {
        AskResponse response = answers.ask("How many vehicles did Tesla deliver in 2026?", "TSLA", null);

        assertThat(response.answer()).isEqualTo(AnswerService.I_DONT_KNOW);
        assertThat(response.citations()).isEmpty();
    }
}
