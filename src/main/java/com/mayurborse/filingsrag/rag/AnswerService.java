package com.mayurborse.filingsrag.rag;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mayurborse.filingsrag.filing.MetadataKeys;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Exercise 4: send the question and the retrieved chunks to the chat model and return the answer
 * with citations.
 */
@Service
public class AnswerService {

    /** Returned without calling the model when retrieval finds nothing. */
    public static final String I_DONT_KNOW = "I don't know. The ingested filings do not answer that question.";

    private static final Pattern MARKER = Pattern.compile("\\[(\\d+(?:\\s*,\\s*\\d+)*)]");

    private final RetrievalService retrieval;
    private final ChatClient chatClient;
    private final String systemPrompt;
    private final String userTemplate;

    public AnswerService(RetrievalService retrieval, ChatClient.Builder chatClientBuilder) {
        this.retrieval = retrieval;
        this.chatClient = chatClientBuilder.build();
        this.systemPrompt = load("prompts/system.st");
        this.userTemplate = load("prompts/user.st");
    }

    public AskResponse ask(String question, String company, Integer topK) {
        List<Document> chunks = retrieval.retrieve(question, company, topK);
        if (chunks.isEmpty()) {
            return new AskResponse(I_DONT_KNOW, List.of());
        }

        String answer = chatClient.prompt()
                .system(systemPrompt)
                .user(u -> u.text(userTemplate)
                        .param("question", question)
                        .param("context", context(chunks)))
                .call()
                .content();
        answer = answer == null ? "" : answer.strip();
        return new AskResponse(answer, citations(answer, chunks));
    }

    /** Chunks numbered [1], [2], ... with company and section, so the model can cite them. */
    static String context(List<Document> chunks) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            sb.append('[').append(i + 1).append("] ")
                    .append(chunk.getMetadata().get(MetadataKeys.COMPANY_NAME)).append(", ")
                    .append(chunk.getMetadata().get(MetadataKeys.FORM)).append(' ')
                    .append(chunk.getMetadata().get(MetadataKeys.FISCAL_YEAR)).append(", ")
                    .append(chunk.getMetadata().get(MetadataKeys.SECTION)).append('\n')
                    .append(chunk.getText()).append("\n\n");
        }
        return sb.toString().strip();
    }

    /**
     * "I don't know" answers cite nothing. Otherwise cite the chunks the answer refers to with [n]
     * markers, or every retrieved chunk if the answer has no markers.
     */
    static List<Citation> citations(String answer, List<Document> chunks) {
        if (answer.toLowerCase(Locale.ROOT).startsWith("i don't know")) {
            return List.of();
        }
        TreeSet<Integer> cited = new TreeSet<>();
        Matcher m = MARKER.matcher(answer);
        while (m.find()) {
            for (String n : m.group(1).split(",")) {
                int number = Integer.parseInt(n.strip());
                if (number >= 1 && number <= chunks.size()) {
                    cited.add(number);
                }
            }
        }
        if (cited.isEmpty()) {
            for (int i = 1; i <= chunks.size(); i++) {
                cited.add(i);
            }
        }
        List<Citation> citations = new ArrayList<>();
        for (int n : cited) {
            citations.add(toCitation(n, chunks.get(n - 1)));
        }
        return citations;
    }

    static Citation toCitation(int n, Document chunk) {
        Map<String, Object> meta = chunk.getMetadata();
        Object index = meta.get(MetadataKeys.CHUNK_INDEX);
        return new Citation(n,
                (String) meta.get(MetadataKeys.COMPANY),
                (String) meta.get(MetadataKeys.SECTION),
                (String) meta.get(MetadataKeys.SOURCE),
                index instanceof Number number ? number.intValue() : null,
                chunk.getScore(),
                chunk.getText());
    }

    private static String load(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
