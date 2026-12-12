package com.promptforge.config;

import com.promptforge.entity.Model;
import com.promptforge.entity.User;
import com.promptforge.repository.ModelRepository;
import com.promptforge.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds the default admin account on first run (credentials via env vars). */
@Slf4j
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ModelRepository modelRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.admin-email:admin@promptforge.ai}")
    private String adminEmail;

    @Value("${app.seed.admin-password:ChangeMe!2026}")
    private String adminPassword;

    public DataSeeder(UserRepository userRepository, ModelRepository modelRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.modelRepository = modelRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Model catalog verified against the account's /v1/models list (2026-12).
    // Costs are USD per 1M tokens; null = pricing not yet verified — never invent prices.
    private static final Object[][] MODEL_CATALOG = {
        {"gpt-5.4-mini",        "GPT-5.4 Mini",         null,   null, 128000, true},
        {"gpt-5.4-nano",        "GPT-5.4 Nano",         null,   null,  64000, true},
        {"gpt-5.1",             "GPT-5.1",              null,   null, 128000, true},
        {"gpt-4.1",             "GPT-4.1",              2.00,   8.00,  32768, true},
        {"gpt-4.1-mini",        "GPT-4.1 Mini",         0.40,   1.60,  32768, true},
        {"gpt-4o",              "GPT-4o",               2.50,  10.00,  16384, true},
        {"gpt-4o-mini",         "GPT-4o Mini",          0.15,   0.60,  16384, true},
        {"text-embedding-3-small", "text-embedding-3-small", 0.02, 0.00, null, false},
    };

    // Deprecated upstream — disable if present in an existing database.
    private static final String[] DEPRECATED_MODELS = {
        "gpt-5", "gpt-5-mini", "gpt-5-nano", "o4-mini"
    };

    @Override
    public void run(String... args) {
        seedModels();
        if (userRepository.count() == 0) {
            userRepository.save(User.builder()
                    .email(adminEmail)
                    .passwordHash(passwordEncoder.encode(adminPassword))
                    .displayName("Platform Admin")
                    .role(User.Role.ADMIN)
                    .enabled(true)
                    .build());
            log.info("Seeded admin user: {}", adminEmail);
        }
    }

    private void seedModels() {
        int added = 0;
        for (Object[] row : MODEL_CATALOG) {
            String name = (String) row[0];
            if (modelRepository.findByModelName(name).isPresent()) continue;
            modelRepository.save(Model.builder()
                    .provider("openai")
                    .modelName(name)
                    .displayName((String) row[1])
                    .inputCostPer1m((Double) row[2])
                    .outputCostPer1m((Double) row[3])
                    .maxOutputTokens((Integer) row[4])
                    .supportsJson((Boolean) row[5])
                    .enabled(true)
                    .build());
            added++;
        }
        int disabled = 0;
        for (String deprecated : DEPRECATED_MODELS) {
            var m = modelRepository.findByModelName(deprecated);
            if (m.isPresent() && m.get().isEnabled()) {
                m.get().setEnabled(false);
                modelRepository.save(m.get());
                disabled++;
            }
        }
        if (disabled > 0) log.info("Disabled {} deprecated models", disabled);
        if (added > 0) log.info("Seeded {} models into catalog", added);
    }
}
