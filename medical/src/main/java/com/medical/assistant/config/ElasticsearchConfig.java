package com.medical.assistant.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.medical.assistant.properties.ExternalEsProperties;
import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.message.BasicHeader;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Configuration
public class ElasticsearchConfig {

    @Bean
    public RestClient elasticsearchRestClient(ExternalEsProperties externalEsProperties) {
        RestClientBuilder builder = RestClient.builder(HttpHost.create(externalEsProperties.getUrl()));

        if (externalEsProperties.getUsername() != null && !externalEsProperties.getUsername().isBlank()) {
            String credentials = externalEsProperties.getUsername() + ":" +
                    (externalEsProperties.getPassword() == null ? "" : externalEsProperties.getPassword());
            String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
            Header[] defaultHeaders = {new BasicHeader("Authorization", "Basic " + encoded)};
            builder.setDefaultHeaders(defaultHeaders);
        }
        return builder.build();
    }

    @Bean
    public ElasticsearchClient elasticsearchClient(RestClient restClient) {
        return new ElasticsearchClient(new RestClientTransport(restClient, new JacksonJsonpMapper()));
    }
}
