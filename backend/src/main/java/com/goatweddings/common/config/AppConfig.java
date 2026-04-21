package com.goatweddings.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * General application beans that don't fit in a specific config class.
 */
@Configuration
public class AppConfig {

    /**
     * RestTemplate for outbound HTTP calls (e.g. Anthropic API).
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
