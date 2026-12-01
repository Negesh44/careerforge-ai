package com.careerforge.backend.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class MlClientConfig {

    @Bean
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
}
