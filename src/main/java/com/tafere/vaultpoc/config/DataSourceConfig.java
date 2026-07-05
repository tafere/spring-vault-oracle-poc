package com.tafere.vaultpoc.config;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.tafere.vaultpoc.service.VaultDbCredentialsService;
import com.tafere.vaultpoc.service.VaultDbCredentialsService.DbCredentials;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Builds the Hikari connection pool at startup using credentials fetched
 * live from Vault — the password is never stored in application.yml.
 */
@Configuration
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);

    @Bean(destroyMethod = "close")
    public HikariDataSource dataSource(
            VaultDbCredentialsService credentialsService,
            @Value("${app.datasource.url}") String jdbcUrl) {

        DbCredentials creds = credentialsService.fetchCurrentCredentials();

        // PoC ONLY: logging a real password is a terrible idea anywhere else.
        log.info("========================================================================");
        log.info("[STARTUP] {} | Initial credentials pulled from Vault", LocalDateTime.now());
        log.info("[STARTUP] DB user     : {}", creds.username());
        log.info("[STARTUP] DB password : {}   (PoC — never log this in real life!)", creds.password());
        log.info("[STARTUP] Last Vault rotation: {}", creds.lastVaultRotation());
        log.info("========================================================================");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(creds.username());
        config.setPassword(creds.password());
        config.setMaximumPoolSize(5);
        config.setPoolName("oracle-vault-pool");

        return new HikariDataSource(config);
    }
}
