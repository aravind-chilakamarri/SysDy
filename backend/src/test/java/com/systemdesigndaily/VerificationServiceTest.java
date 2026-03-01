package com.systemdesigndaily;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import com.systemdesigndaily.repository.ValidationReportRepository;
import com.systemdesigndaily.service.LearningPackService;
import com.systemdesigndaily.service.PromptService;
import com.systemdesigndaily.service.VerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class VerificationServiceTest {

    @Mock
    private ValidationReportRepository validationReportRepository;

    @Mock
    private ArticleChunkRepository articleChunkRepository;

    @Mock
    private LearningPackService learningPackService;

    @Mock
    private LlmClient llmClient;

    @Mock
    private PromptService promptService;

    private VerificationService verificationService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        AppConfig.AppProperties appProperties = new AppConfig.AppProperties();
        appProperties.setMaxVerificationIterations(3);

        verificationService = new VerificationService(
                validationReportRepository,
                articleChunkRepository,
                learningPackService,
                llmClient,
                promptService,
                objectMapper,
                appProperties
        );
    }

    @Test
    void parseVerificationResult_shouldParseValidJson() {
        String response = """
                {
                  "score": 0.85,
                  "issues": [
                    "Minor unsupported claim in section 2",
                    "Citation reference off by one"
                  ]
                }
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "faithfulness");

        assertEquals(0.85, result.score(), 0.001);
        assertEquals(2, result.issues().size());
        assertTrue(result.issues().get(0).contains("unsupported claim"));
    }

    @Test
    void parseVerificationResult_shouldHandleJsonInCodeBlock() {
        String response = """
                ```json
                {
                  "score": 0.92,
                  "issues": ["Minor issue found"]
                }
                ```
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "coverage");

        assertEquals(0.92, result.score(), 0.001);
        assertEquals(1, result.issues().size());
    }

    @Test
    void parseVerificationResult_shouldHandleEmptyIssues() {
        String response = """
                {
                  "score": 1.0,
                  "issues": []
                }
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "clarity");

        assertEquals(1.0, result.score(), 0.001);
        assertTrue(result.issues().isEmpty());
    }

    @Test
    void parseVerificationResult_shouldHandleInvalidJson() {
        String response = "This is not JSON at all";

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "faithfulness");

        assertEquals(0.0, result.score(), 0.001);
        assertFalse(result.issues().isEmpty());
        assertTrue(result.issues().getFirst().contains("Failed to parse"));
    }

    @Test
    void parseVerificationResult_shouldHandleMissingFields() {
        String response = """
                {
                  "some_other_field": "value"
                }
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "coverage");

        assertEquals(0.0, result.score(), 0.001);
        assertTrue(result.issues().isEmpty());
    }

    @Test
    void parseVerificationResult_shouldHandlePerfectScore() {
        String response = """
                {
                  "score": 1.0,
                  "issues": []
                }
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "faithfulness");

        assertEquals(1.0, result.score(), 0.001);
        assertTrue(result.issues().isEmpty());
    }

    @Test
    void parseVerificationResult_shouldHandleZeroScore() {
        String response = """
                {
                  "score": 0.0,
                  "issues": [
                    "Major hallucination detected",
                    "Content entirely fabricated",
                    "No citations match source"
                  ]
                }
                """;

        VerificationService.VerificationResult result =
                verificationService.parseVerificationResult(response, "faithfulness");

        assertEquals(0.0, result.score(), 0.001);
        assertEquals(3, result.issues().size());
    }
}
