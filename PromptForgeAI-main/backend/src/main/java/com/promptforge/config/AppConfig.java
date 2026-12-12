package com.promptforge.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({OpenAiProperties.class, RateLimitProperties.class,
        com.promptforge.config.UploadProperties.class})
public class AppConfig {
}
