package com.mayurborse.filingsrag.rag;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Exercise 4: send the question and the retrieved chunks to the chat model and return the answer
 * with citations.
 *
 * <p>Tests: AnswerServiceTest. Run them with {@code ./gradlew test -Pex=ex4}. See LAB.md.
 */
@Service
public class AnswerService {

    /** Return this without calling the model when retrieval finds nothing. */
    public static final String I_DONT_KNOW = "I don't know. The ingested filings do not answer that question.";

    private final RetrievalService retrieval;
    private final ChatClient chatClient;
    /** src/main/resources/prompts/system.st: you write this one. */
    private final String systemPrompt;
    /** src/main/resources/prompts/user.st: a template with {context} and {question}. */
    private final String userTemplate;

    public AnswerService(RetrievalService retrieval, ChatClient.Builder chatClientBuilder) {
        this.retrieval = retrieval;
        this.chatClient = chatClientBuilder.build();
        this.systemPrompt = load("prompts/system.st");
        this.userTemplate = load("prompts/user.st");
    }

    /**
     * 1. Retrieve chunks for the question (pass company and topK through).
     * 2. Nothing retrieved: return I_DONT_KNOW with no citations, and do not call the model.
     * 3. Number the chunks [1], [2], ... and label each with company name and section.
     * 4. Call the model with the system prompt and the user template (params "context", "question").
     * 5. Citations: none if the answer starts with "I don't know"; otherwise the chunks the answer
     *    cites with [n] or [n, m] markers (ignore numbers that point at no chunk); if it cites none,
     *    every retrieved chunk.
     */
    public AskResponse ask(String question, String company, Integer topK) {
        // TODO Exercise 4
        throw new UnsupportedOperationException("TODO Exercise 4: AnswerService.ask");
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
