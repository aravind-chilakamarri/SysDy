package com.systemdesigndaily.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PromptService {

    private static final Logger log = LoggerFactory.getLogger(PromptService.class);
    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    /**
     * Load a prompt template from the classpath and fill in variables.
     * Templates use {{variable}} placeholders.
     */
    public String render(String templateName, Map<String, String> variables) {
        String template = loadTemplate(templateName);
        String rendered = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return rendered;
    }

    /**
     * Load a raw template without variable substitution.
     */
    public String loadTemplate(String templateName) {
        return templateCache.computeIfAbsent(templateName, name -> {
            try {
                ClassPathResource resource = new ClassPathResource("prompts/" + name);
                return resource.getContentAsString(StandardCharsets.UTF_8);
            } catch (IOException e) {
                log.error("Failed to load prompt template: {}", name, e);
                throw new RuntimeException("Failed to load prompt template: " + name, e);
            }
        });
    }
}
