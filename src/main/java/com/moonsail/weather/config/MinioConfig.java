package com.moonsail.weather.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MinioConfig {

    // === 岸端 MinIO 配置 ===
    @Value("${minio.remote.endpoint}")
    private String remoteEndpoint;
    @Value("${minio.remote.access-key}")
    private String remoteAccessKey;
    @Value("${minio.remote.secret-key}")
    private String remoteSecretKey;

    // === 本地 MinIO 配置 ===
    @Value("${minio.local.endpoint}")
    private String localEndpoint;
    @Value("${minio.local.access-key}")
    private String localAccessKey;
    @Value("${minio.local.secret-key}")
    private String localSecretKey;

    /**
     * 1. 岸端客户端 (用于拉取)
     */
    @Bean(name = "remoteMinioClient")
    public MinioClient remoteMinioClient() {
        return MinioClient.builder()
                .endpoint(remoteEndpoint)
                .credentials(remoteAccessKey, remoteSecretKey)
                .build();
    }

    /**
     * 2. 本地客户端 (用于存储)
     */
    @Bean(name = "localMinioClient")
    public MinioClient localMinioClient() {
        return MinioClient.builder()
                .endpoint(localEndpoint)
                .credentials(localAccessKey, localSecretKey)
                .build();
    }
}