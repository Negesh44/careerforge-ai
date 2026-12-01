package com.careerforge.backend.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class MlClientConfig {

    @Bean
    @Primary
    public RestClient mlRestClient(
        RestClient.Builder builder,
        @Value("${ml.service.url:http://localhost:8000}") String mlServiceUrl,
        @Value("${ml.service.connect-timeout-ms:5000}") int connectTimeoutMs,
        @Value("${ml.service.read-timeout-ms:8000}") int readTimeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return builder
            .baseUrl(mlServiceUrl)
            .requestFactory(requestFactory)
            .build();
    }

    @Bean
    @Qualifier("ragRestClient")
    public RestClient ragRestClient(
        RestClient.Builder builder,
        @Value("${ai.service.url:${ml.service.url:http://localhost:8000}}") String aiServiceUrl,
        @Value("${ml.service.connect-timeout-ms:5000}") int connectTimeoutMs,
        @Value("${rag.service.read-timeout-ms:25000}") int ragReadTimeoutMs
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(ragReadTimeoutMs));

        return builder
            .baseUrl(aiServiceUrl)
            .requestFactory(requestFactory)
            .build();
    }
}
