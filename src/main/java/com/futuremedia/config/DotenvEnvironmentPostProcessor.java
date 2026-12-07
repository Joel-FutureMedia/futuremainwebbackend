package com.futuremedia.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.logging.Log;

/**
 * Loads backend/.env and then backend/.env.local into the Spring environment.
 * Real process environment variables stay ahead of these files.
 */
public class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private final Log log;

    public DotenvEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(DotenvEnvironmentPostProcessor.class);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path dir = envDirectory();
        Map<String, Object> values = new LinkedHashMap<>();
        boolean env = readFile(dir.resolve(".env"), values);
        boolean local = readFile(dir.resolve(".env.local"), values);
        if (values.isEmpty()) {
            log.warn("No .env or .env.local values found in " + dir);
            return;
        }
        MutablePropertySources sources = environment.getPropertySources();
        MapPropertySource source = new MapPropertySource("dotenv", values);
        if (sources.contains("systemEnvironment")) {
            sources.addAfter("systemEnvironment", source);
        } else {
            sources.addFirst(source);
        }
        log.info("Loaded environment from " + dir
                + (env ? " (.env" : " (")
                + (local ? (env ? " + .env.local)" : ".env.local)") : ")"));
    }

    private boolean readFile(Path file, Map<String, Object> values) {
        if (!Files.isRegularFile(file)) {
            return false;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            log.warn("Could not read " + file + ": " + ex.getMessage());
            return false;
        }
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring(7).trim();
            }
            int split = line.indexOf('=');
            if (split <= 0) {
                continue;
            }
            String key = line.substring(0, split).trim();
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) {
                continue;
            }
            String value = line.substring(split + 1).trim();
            if (value.length() >= 2) {
                char start = value.charAt(0);
                char end = value.charAt(value.length() - 1);
                if ((start == '"' && end == '"') || (start == '\'' && end == '\'')) {
                    value = value.substring(1, value.length() - 1);
                }
            }
            values.put(key, value);
        }
        return true;
    }

    private Path envDirectory() {
        Path cwd = Path.of("").toAbsolutePath().normalize();
        List<Path> dirs = new ArrayList<>();
        dirs.add(cwd);
        dirs.add(cwd.resolve("backend"));
        Path parent = cwd.getParent();
        if (parent != null) {
            dirs.add(parent.resolve("backend"));
        }
        for (Path dir : dirs) {
            if (Files.isRegularFile(dir.resolve(".env")) || Files.isRegularFile(dir.resolve(".env.local"))) {
                return dir;
            }
        }
        return cwd;
    }
}
