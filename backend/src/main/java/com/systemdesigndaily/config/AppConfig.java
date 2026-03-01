package com.systemdesigndaily.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class AppConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }

    @Bean
    @ConfigurationProperties(prefix = "app")
    public AppProperties appProperties() {
        return new AppProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "openai")
    public OpenAiProperties openAiProperties() {
        return new OpenAiProperties();
    }

    public static class AppProperties {
        private String dailySelectionCron;
        private int maxVerificationIterations = 3;
        private int chunkSize = 700;
        private int chunkOverlap = 100;
        private int embeddingDimensions = 1536;

        public String getDailySelectionCron() { return dailySelectionCron; }
        public void setDailySelectionCron(String dailySelectionCron) { this.dailySelectionCron = dailySelectionCron; }
        public int getMaxVerificationIterations() { return maxVerificationIterations; }
        public void setMaxVerificationIterations(int maxVerificationIterations) { this.maxVerificationIterations = maxVerificationIterations; }
        public int getChunkSize() { return chunkSize; }
        public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }
        public int getChunkOverlap() { return chunkOverlap; }
        public void setChunkOverlap(int chunkOverlap) { this.chunkOverlap = chunkOverlap; }
        public int getEmbeddingDimensions() { return embeddingDimensions; }
        public void setEmbeddingDimensions(int embeddingDimensions) { this.embeddingDimensions = embeddingDimensions; }
    }

    public static class OpenAiProperties {
        private String apiKey;
        private String model = "gpt-4o";
        private String embeddingModel = "text-embedding-3-small";
        private String baseUrl = "https://api.openai.com";

        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getEmbeddingModel() { return embeddingModel; }
        public void setEmbeddingModel(String embeddingModel) { this.embeddingModel = embeddingModel; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    }
}
