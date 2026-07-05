package com.tafere.vaultpoc.service;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.tafere.vaultpoc.service.VaultDbCredentialsService.DbCredentials;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Vault rotates the Oracle password every 5 minutes (rotation_period=300 on
 * the static role). This monitor polls Vault every 30 seconds (configurable);
 * when it sees a NEW password it:
 *
 *   1. Logs the exact time of the change and the new password (PoC only!)
 *   2. Hot-swaps username/password into the running Hikari pool
 *   3. Soft-evicts idle connections so new ones use the new password
 *
 * Existing checked-out connections keep working — Oracle only validates the
 * password at connect time.
 */
@Service
public class PasswordRotationMonitor {

    private static final Logger log = LoggerFactory.getLogger(PasswordRotationMonitor.class);

    private final VaultDbCredentialsService credentialsService;
    private final HikariDataSource dataSource;
    private final AtomicReference<String> currentPassword = new AtomicReference<>();

    public PasswordRotationMonitor(VaultDbCredentialsService credentialsService,
                                   HikariDataSource dataSource) {
        this.credentialsService = credentialsService;
        this.dataSource = dataSource;
        this.currentPassword.set(dataSource.getPassword());
    }

    @Scheduled(fixedRateString = "${app.rotation.poll-interval-ms:30000}",
               initialDelayString = "${app.rotation.poll-interval-ms:30000}")
    public void checkForRotation() {
        try {
            DbCredentials creds = credentialsService.fetchCurrentCredentials();
            String oldPassword = currentPassword.get();

            if (creds.password().equals(oldPassword)) {
                log.debug("No rotation detected. Password unchanged.");
                return;
            }

            // ---- Rotation detected ----
            LocalDateTime now = LocalDateTime.now();
            log.info("************************************************************************");
            log.info("*** PASSWORD ROTATED BY VAULT ***");
            log.info("*** Detected at (app clock) : {}", now);
            log.info("*** Vault rotation timestamp: {}", creds.lastVaultRotation());
            log.info("*** DB user                 : {}", creds.username());
            log.info("*** OLD password            : {}", oldPassword);
            log.info("*** NEW password            : {}   (PoC — never log passwords in prod!)", creds.password());
            log.info("************************************************************************");

            // Hot-swap credentials into the live pool
            dataSource.getHikariConfigMXBean().setUsername(creds.username());
            dataSource.getHikariConfigMXBean().setPassword(creds.password());
            // Retire idle connections so future connections authenticate with the new password
            dataSource.getHikariPoolMXBean().softEvictConnections();

            currentPassword.set(creds.password());
            log.info("Hikari pool updated with new credentials and idle connections evicted.");

        } catch (Exception e) {
            log.error("Failed to check/apply Vault credential rotation: {}", e.getMessage(), e);
        }
    }
}
