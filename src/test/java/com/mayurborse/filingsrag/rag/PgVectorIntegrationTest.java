package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mayurborse.filingsrag.config.RagProperties;
import com.mayurborse.filingsrag.filing.FilingTextExtractor;
import com.mayurborse.filingsrag.filing.MetadataKeys;
import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.filing.TenKSectionSplitter;
import com.mayurborse.filingsrag.support.HashingEmbeddingModel;
import com.mayurborse.filingsrag.support.TestFilings;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.GLOBEX;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises 2 and 3 against a real PostgreSQL + pgvector in a throwaway container (Testcontainers).
 * Embeddings come from the stub model, so Ollama is not needed. Skipped when Docker is not running.
 * Needs exercises 1, 2 and 3. Runs with ./gradlew test -Pex=ex3 (or the full ./gradlew test).
 */
@Tag("ex3")
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Exercises 2+3 on real pgvector")
class PgVectorIntegrationTest {

    private static final String TABLE = "test_chunks";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    static HikariDataSource dataSource;
    static JdbcTemplate jdbc;
    static PgVectorStore store;
    static IngestionService ingestion;
    static RetrievalService retrieval;

    @BeforeAll
    static void setUp() throws Exception {
        dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(POSTGRES.getJdbcUrl());
        dataSource.setUsername(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        jdbc = new JdbcTemplate(dataSource);

        store = PgVectorStore.builder(jdbc, new HashingEmbeddingModel(768))
                .vectorTableName(TABLE)
                .dimensions(768)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(true)
                .build();
        store.afterPropertiesSet(); // creates the vector extension, the table and the HNSW index

        RagProperties props = TestFilings.properties(400, 80, 16, 3, 0.2);
        SampleRepository samples = new SampleRepository(props, new ObjectMapper(), new FilingTextExtractor());
        ingestion = new IngestionService(new TenKSectionSplitter(), new FilingChunker(props), store, samples, props);
        retrieval = new RetrievalService(store, props);

        ingestion.ingest(TestFilings.acmeText(), ACME);
        ingestion.ingest(TestFilings.globexText(), GLOBEX);
    }

    @AfterAll
    static void tearDown() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    private static int rowsFor(String source) {
        return jdbc.queryForObject("SELECT count(*) FROM " + TABLE + " WHERE metadata->>'source' = ?",
                Integer.class, source);
    }

    @Test
    void reIngestReplacesRowsInsteadOfAddingThem() {
        int before = rowsFor(ACME.source());
        IngestResult again = ingestion.ingest(TestFilings.acmeText(), ACME);

        assertThat(before).isEqualTo(again.chunks());
        assertThat(rowsFor(ACME.source())).isEqualTo(again.chunks());
        assertThat(rowsFor(GLOBEX.source())).isPositive();
    }

    @Test
    void companyFilterBecomesAJsonPathFilterInSql() {
        List<Document> found = retrieval.retrieve("How many full-time employees does Acme have?", "GLBX", 3);

        assertThat(found).isNotEmpty();
        assertThat(found).allSatisfy(d -> assertThat(d.getMetadata()).containsEntry(MetadataKeys.COMPANY, "GLBX"));
        assertThat(found.get(0).getText()).contains("9,800");
    }

    @Test
    void rawSqlWithTheCosineDistanceOperator() {
        // What PgVectorStore runs for you: order by cosine distance (<=>), smallest first.
        String query = java.util.Arrays.toString(new HashingEmbeddingModel(768).embed("Where is Globex headquartered?"));
        String best = jdbc.queryForObject(
                "SELECT content FROM " + TABLE + " ORDER BY embedding <=> ?::vector LIMIT 1", String.class, query);

        assertThat(best).contains("Cypress Creek");
    }
}
