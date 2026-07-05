package com.tafere.vaultpoc.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.vault.core.VaultTemplate;
import org.springframework.vault.support.VaultResponse;

/**
 * Reads the current Oracle username/password from Vault's database
 * secrets engine (static role). Vault itself rotates the password in
 * Oracle every 5 minutes; this endpoint always returns the current one.
 *
 * Vault path example: database/static-creds/oracle-static
 */
@Service
public class VaultDbCredentialsService {

    public record DbCredentials(String username, String password, String lastVaultRotation) {}

    private final VaultTemplate vaultTemplate;
    private final String staticCredsPath;

    public VaultDbCredentialsService(
            VaultTemplate vaultTemplate,
            @Value("${app.vault.static-creds-path}") String staticCredsPath) {
        this.vaultTemplate = vaultTemplate;
        this.staticCredsPath = staticCredsPath;
    }

    public DbCredentials fetchCurrentCredentials() {
        VaultResponse response = vaultTemplate.read(staticCredsPath);
        if (response == null || response.getData() == null) {
            throw new IllegalStateException(
                    "No credentials found in Vault at path: " + staticCredsPath
                    + " — did you run scripts/vault-setup.sh ?");
        }
        Map<String, Object> data = response.getData();
        return new DbCredentials(
                String.valueOf(data.get("username")),
                String.valueOf(data.get("password")),
                String.valueOf(data.get("last_vault_rotation")));
    }
}
