package com.systemdesigndaily.llm;

import java.util.List;

/**
 * Interface for LLM interactions (completions and embeddings).
 */
public interface LlmClient {

    /**
     * Generate a completion given system and user prompts.
     */
    String complete(String systemPrompt, String userPrompt);

    /**
     * Generate a completion with a JSON schema constraint.
     */
    String complete(String systemPrompt, String userPrompt, String jsonSchema);

    /**
     * Generate an embedding for a single text.
     */
    float[] embed(String text);

    /**
     * Generate embeddings for a batch of texts.
     */
    List<float[]> embedBatch(List<String> texts);
}
