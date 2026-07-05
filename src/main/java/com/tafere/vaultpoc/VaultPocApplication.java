package com.tafere.vaultpoc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Hello World PoC: Spring Boot 3.x + Java 21 + Oracle + HashiCorp Vault.
 *
 * Vault's database secrets engine rotates the Oracle user's password every
 * 5 minutes (static role, rotation_period=300). This app polls Vault, detects
 * the rotation, logs the time and the NEW PASSWORD IN PLAIN TEXT (PoC only!),
 * and hot-swaps the credentials into the live Hikari connection pool.
 */
@SpringBootApplication
@EnableScheduling
public class VaultPocApplication {

    public static void main(String[] args) {
        SpringApplication.run(VaultPocApplication.class, args);
    }
}
