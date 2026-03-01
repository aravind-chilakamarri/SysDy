package com.systemdesigndaily.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.systemdesigndaily.config.AppConfig;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OpenAiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiLlmClient.class);
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_BACKOFF_MS = 1000;

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final AppConfig.OpenAiProperties openAiProperties;

    public OpenAiLlmClient(ObjectMapper objectMapper, AppConfig.OpenAiProperties openAiProperties) {
        this.objectMapper = objectMapper;
        this.openAiProperties = openAiProperties;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        return complete(systemPrompt, userPrompt, null);
    }

    @Override
    public String complete(String systemPrompt, String userPrompt, String jsonSchema) {
        ObjectNode requestBody = objectMapper.createObjectNode();
        requestBody.put("model", openAiProperties.getModel());

        ArrayNode messages = requestBody.putArray("messages");

        ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", systemPrompt);

        ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", userPrompt);

        if (jsonSchema != null && !jsonSchema.isBlank()) {
            ObjectNode responseFormat = requestBody.putObject("response_format");
            responseFormat.put("type", "json_object");
        }

        requestBody.put("temperature", 0.3);
        requestBody.put("max_tokens", 12000);

        String responseJson = executeWithRetry(
                openAiProperties.getBaseUrl() + "/v1/chat/completions",
                requestBody.toString()
        );

        try {
            JsonNode response = objectMapper.readTree(responseJson);
            return response.path("choices").path(0).path("message").path("content").asText();
        } catch (Exception e) {
            log.error("Failed to parse OpenAI completion response", e);
            throw new RuntimeException("Failed to parse OpenAI response", e);
        }
    }

    @Override
    public float[] embed(String text) {
        List<float[]> results = embedBatch(List.of(text));
        return results.getFirst();
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        ObjectNode requestBody = objectMapper.createObjectNode();
        requestBody.put("model", openAiProperties.getEmbeddingModel());

        ArrayNode inputArray = requestBody.putArray("input");
        for (String text : texts) {
            inputArray.add(text);
        }

        String responseJson = executeWithRetry(
                openAiProperties.getBaseUrl() + "/v1/embeddings",
                requestBody.toString()
        );

        try {
            JsonNode response = objectMapper.readTree(responseJson);
            JsonNode data = response.path("data");

            List<float[]> embeddings = new ArrayList<>();
            for (JsonNode item : data) {
                JsonNode embeddingNode = item.path("embedding");
                float[] embedding = new float[embeddingNode.size()];
                for (int i = 0; i < embeddingNode.size(); i++) {
                    embedding[i] = (float) embeddingNode.get(i).asDouble();
                }
                embeddings.add(embedding);
            }

            return embeddings;
        } catch (Exception e) {
            log.error("Failed to parse OpenAI embedding response", e);
            throw new RuntimeException("Failed to parse embedding response", e);
        }
    }

    private String executeWithRetry(String url, String body) {
        long backoff = INITIAL_BACKOFF_MS;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("Authorization", "Bearer " + openAiProperties.getApiKey())
                        .addHeader("Content-Type", "application/json")
                        .post(RequestBody.create(body, JSON_MEDIA_TYPE))
                        .build();

                try (Response response = httpClient.newCall(request).execute()) {
                    ResponseBody responseBody = response.body();
                    String responseStr = responseBody != null ? responseBody.string() : "";

                    if (response.isSuccessful()) {
                        return responseStr;
                    }

                    // Rate limited or server error - retry
                    if (response.code() == 429 || response.code() >= 500) {
                        log.warn("OpenAI API returned {} on attempt {}/{}, retrying in {}ms",
                                response.code(), attempt, MAX_RETRIES, backoff);

                        if (attempt < MAX_RETRIES) {
                            Thread.sleep(backoff);
                            backoff *= 2; // Exponential backoff
                            continue;
                        }
                    }

                    throw new RuntimeException("OpenAI API error (HTTP " + response.code() + "): " + responseStr);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Request interrupted", e);
            } catch (IOException e) {
                log.warn("OpenAI API request failed on attempt {}/{}: {}", attempt, MAX_RETRIES, e.getMessage());
                if (attempt == MAX_RETRIES) {
                    throw new RuntimeException("OpenAI API request failed after " + MAX_RETRIES + " attempts", e);
                }
                try {
                    Thread.sleep(backoff);
                    backoff *= 2;
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Request interrupted", ie);
                }
            }
        }

        throw new RuntimeException("OpenAI API request failed after all retries");
    }
}
