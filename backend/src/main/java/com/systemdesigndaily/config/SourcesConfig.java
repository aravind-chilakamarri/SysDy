package com.systemdesigndaily.config;

import com.systemdesigndaily.entity.Source;
import com.systemdesigndaily.repository.SourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Configuration
public class SourcesConfig {

    @Component
    public static class SourceSeeder implements ApplicationRunner {

        private static final Logger log = LoggerFactory.getLogger(SourceSeeder.class);

        private final SourceRepository sourceRepository;

        public SourceSeeder(SourceRepository sourceRepository) {
            this.sourceRepository = sourceRepository;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void run(ApplicationArguments args) {
            try {
                ClassPathResource resource = new ClassPathResource("sources.yml");
                if (!resource.exists()) {
                    log.info("sources.yml not found on classpath, skipping source seeding");
                    return;
                }

                Yaml yaml = new Yaml();
                Map<String, Object> data;
                try (InputStream is = resource.getInputStream()) {
                    data = yaml.load(is);
                }

                if (data == null || !data.containsKey("sources")) {
                    log.info("No sources defined in sources.yml");
                    return;
                }

                List<Map<String, Object>> sources = (List<Map<String, Object>>) data.get("sources");
                int seeded = 0;

                for (Map<String, Object> s : sources) {
                    String name = (String) s.get("name");
                    if (name == null) continue;

                    if (sourceRepository.findByName(name).isEmpty()) {
                        Source source = Source.builder()
                                .name(name)
                                .type((String) s.getOrDefault("type", "RSS"))
                                .baseUrl((String) s.get("base_url"))
                                .rssUrl((String) s.get("rss_url"))
                                .weight(s.get("weight") != null ? ((Number) s.get("weight")).intValue() : 5)
                                .isEnabled(true)
                                .build();
                        sourceRepository.save(source);
                        seeded++;
                    }
                }

                log.info("Source seeding complete: {} new sources added, {} total", seeded, sourceRepository.count());
            } catch (Exception e) {
                log.error("Failed to seed sources from sources.yml: {}", e.getMessage(), e);
            }
        }
    }
}
