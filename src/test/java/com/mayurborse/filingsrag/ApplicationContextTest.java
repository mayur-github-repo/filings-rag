package com.mayurborse.filingsrag;

import com.mayurborse.filingsrag.rag.AnswerService;
import com.mayurborse.filingsrag.support.FakeChatModel;
import com.mayurborse.filingsrag.support.HashingEmbeddingModel;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;

/** The whole app wires up with stub models and an in-memory vector store (no Postgres, no Ollama). */
@SpringBootTest(properties = {
        "spring.ai.model.chat=none",
        "spring.ai.model.embedding=none",
        "spring.ai.vectorstore.type=none",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration"
})
class ApplicationContextTest {

    @TestConfiguration
    static class StubModels {
        @Bean
        EmbeddingModel embeddingModel() {
            return new HashingEmbeddingModel();
        }

        @Bean
        ChatModel chatModel() {
            return new FakeChatModel();
        }

        @Bean
        VectorStore vectorStore(EmbeddingModel embeddingModel) {
            return SimpleVectorStore.builder(embeddingModel).build();
        }
    }

    @Autowired
    AnswerService answers;

    @Test
    void contextLoads() {
        assertThat(answers).isNotNull();
    }
}
