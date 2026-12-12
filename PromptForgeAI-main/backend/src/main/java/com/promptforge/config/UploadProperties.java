package com.promptforge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(String maxFileSize, String maxRequestSize) {

    public long maxFileSizeBytes() {
        return parseSize(maxFileSize);
    }

    public long maxRequestSizeBytes() {
        return parseSize(maxRequestSize);
    }

    static long parseSize(String value) {
        String v = value.trim().toUpperCase();
        long multiplier = 1;
        if (v.endsWith("KB")) { multiplier = 1024; v = v.substring(0, v.length() - 2); }
        else if (v.endsWith("MB")) { multiplier = 1024 * 1024; v = v.substring(0, v.length() - 2); }
        else if (v.endsWith("GB")) { multiplier = 1024L * 1024 * 1024; v = v.substring(0, v.length() - 2); }
        return Long.parseLong(v.trim()) * multiplier;
    }
}
