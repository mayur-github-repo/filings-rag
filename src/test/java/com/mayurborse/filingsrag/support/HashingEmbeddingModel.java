package com.mayurborse.filingsrag.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Stub embedding model for tests: no network, same output every time.
 *
 * <p>Each word (minus common stop words) is hashed into one of {@code dimensions} buckets and the
 * counts are scaled to length 1. Texts that share words get a high cosine similarity, texts that
 * share none get a similarity close to 0. That is a bag-of-words model, much weaker than a real
 * embedding model, but good enough to test retrieval logic without Ollama.
 */
public class HashingEmbeddingModel implements EmbeddingModel {

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "did", "do", "does", "for", "from", "has", "have",
            "how", "in", "is", "it", "its", "many", "of", "on", "or", "our", "that", "the", "their", "this",
            "to", "was", "were", "what", "which", "who", "with");

    /** Small constant component so no vector is all zeros (cosine of a zero vector is undefined). */
    private static final float BIAS = 0.05f;

    private final int dimensions;

    public HashingEmbeddingModel() {
        this(768);
    }

    public HashingEmbeddingModel(int dimensions) {
        this.dimensions = dimensions;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();
        List<String> inputs = request.getInstructions();
        for (int i = 0; i < inputs.size(); i++) {
            embeddings.add(new Embedding(vector(inputs.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return vector(document.getText());
    }

    @Override
    public int dimensions() {
        return dimensions;
    }

    public float[] vector(String text) {
        float[] v = new float[dimensions];
        v[0] = BIAS;
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (token.length() < 2 || STOP_WORDS.contains(token)) {
                continue;
            }
            v[1 + Math.floorMod(token.hashCode(), dimensions - 1)] += 1f;
        }
        double norm = 0;
        for (float x : v) {
            norm += x * x;
        }
        float scale = (float) (1 / Math.sqrt(norm));
        for (int i = 0; i < v.length; i++) {
            v[i] *= scale;
        }
        return v;
    }
}
