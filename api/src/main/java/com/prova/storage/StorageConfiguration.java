package com.prova.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ObjectStorage.class)
    S3ObjectStorage objectStorage(StorageProperties properties) {
        return new S3ObjectStorage(properties);
    }
}
