package com.tafere.vaultpoc.config;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.vault.authentication.TokenAuthentication;
import org.springframework.vault.client.VaultEndpoint;
import org.springframework.vault.core.VaultTemplate;

/**
 * Minimal Vault client wiring. For a PoC we use plain token auth
 * (the dev server's root token). Never do this in production.
 */
@Configuration
public class VaultConfig {

    @Bean
    public VaultTemplate vaultTemplate(
            @Value("${app.vault.uri}") String vaultUri,
            @Value("${app.vault.token}") String vaultToken) {

        VaultEndpoint endpoint = VaultEndpoint.from(URI.create(vaultUri));
        return new VaultTemplate(endpoint, new TokenAuthentication(vaultToken));
    }
}
