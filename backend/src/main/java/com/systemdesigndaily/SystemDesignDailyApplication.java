package com.systemdesigndaily;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@SpringBootApplication
public class SystemDesignDailyApplication {

    public static void main(String[] args) {
        loadEnvFile();
        SpringApplication.run(SystemDesignDailyApplication.class, args);
    }

    /**
     * Load .env from current working directory so OPENAI_API_KEY etc. are set
     * when running without exporting env vars (e.g. from backend/.env).
     */
    private static void loadEnvFile() {
        Path env = Paths.get(".env").toAbsolutePath();
        if (!Files.isRegularFile(env)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(env);
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq).trim();
                String value = line.substring(eq + 1).trim();
                if (value.startsWith("\"") && value.endsWith("\"")) {
                    value = value.substring(1, value.length() - 1).replace("\\\"", "\"");
                } else if (value.startsWith("'") && value.endsWith("'")) {
                    value = value.substring(1, value.length() - 1).replace("\\'", "'");
                }
                if (!key.isEmpty() && System.getenv(key) == null && System.getProperty(key) == null) {
                    System.setProperty(key, value);
                }
            }
        } catch (IOException ignored) {
            // .env optional
        }
    }
}
