package com.promptforge.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads KEY=VALUE pairs from a local {@code .env} file for development.
 * Checks the working directory first, then its parent (so both
 * {@code backend/.env} and a repo-root {@code .env} work).
 * Real environment variables always take precedence — values are added
 * with lowest precedence via {@link MapPropertySource}.
 */
public class DotEnvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path cwd = Path.of("").toAbsolutePath();
        for (Path candidate : new Path[]{cwd.resolve(".env"), cwd.getParent() != null ? cwd.getParent().resolve(".env") : null}) {
            if (candidate == null || !Files.isRegularFile(candidate)) continue;
            Map<String, Object> props = parse(candidate);
            if (!props.isEmpty()) {
                environment.getPropertySources()
                        .addLast(new MapPropertySource("dotenv:" + candidate, props));
            }
            return; // first found .env wins
        }
    }

    private Map<String, Object> parse(Path file) {
        Map<String, Object> props = new LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(file)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                if (trimmed.startsWith("export ")) trimmed = trimmed.substring(7).trim();
                int eq = trimmed.indexOf('=');
                if (eq <= 0) continue;
                String key = trimmed.substring(0, eq).trim();
                String value = trimmed.substring(eq + 1).trim();
                if ((value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2)
                        || (value.startsWith("'") && value.endsWith("'") && value.length() >= 2)) {
                    value = value.substring(1, value.length() - 1);
                }
                if (!key.isEmpty()) props.put(key, value);
            }
        } catch (IOException ignored) {
            // unreadable .env is non-fatal — env vars / defaults still apply
        }
        return props;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
