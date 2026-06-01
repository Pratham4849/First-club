package com.membership.config;

import io.getunleash.DefaultUnleash;
import io.getunleash.Unleash;
import io.getunleash.util.UnleashConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class UnleashConfiguration {

    @Value("${unleash.api.url}")
    private String apiUrl;

    @Value("${unleash.api.key}")
    private String apiKey;

    @Value("${unleash.app-name}")
    private String appName;

    @Bean
    Unleash unleash() {
        return new DefaultUnleash(
            UnleashConfig.builder()
                .appName(appName)
                .instanceId(appName + "-1")
                .unleashAPI(apiUrl)
                .customHttpHeader("Authorization", apiKey)
                .build()
        );
    }
}
