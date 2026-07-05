# spring-vault-oracle-poc

Hello World proof-of-concept: **Spring Boot 3.5 (Gradle, Java 21) + Oracle + HashiCorp Vault**, where Vault rotates the Oracle database password **every 5 minutes**. The app detects each rotation, **logs the time and the new password** (PoC only — never do this in production!), and hot-swaps the credentials into the live connection pool without restarting.

## How it works

1. Vault's **database secrets engine** owns an Oracle user (`APPUSER`) via a **static role** with `rotation_period=300` (5 minutes). Vault itself runs `ALTER USER ... IDENTIFIED BY <random>` in Oracle on that schedule.
2. On startup, the app fetches the current username/password from Vault (`database/static-creds/oracle-static`) and builds a HikariCP pool. No password is stored in `application.yml`.
3. A scheduled monitor polls Vault every 30 seconds. When the password changes it logs:

```
*** PASSWORD ROTATED BY VAULT ***
*** Detected at (app clock) : 2026-07-05T14:35:02.113
*** Vault rotation timestamp: 2026-07-05T18:35:00.99Z
*** DB user                 : APPUSER
*** OLD password            : Aa1-xxxxxxxxxxxx
*** NEW password            : Bb2-yyyyyyyyyyyy   (PoC — never log passwords in prod!)
```

4. It then updates the Hikari pool's credentials and soft-evicts idle connections, so `GET /hello` keeps working across rotations.

## Prerequisites (macOS)

- Java 21 — `brew install openjdk@21`
- Gradle 8.5+ — `brew install gradle` (or generate a wrapper with `gradle wrapper` and use `./gradlew`)
- Docker Desktop (for local Oracle)
- Homebrew

## Step 1 — Start Oracle locally (Docker)

```bash
docker compose up -d
# Wait ~1-2 min for "DATABASE IS READY TO USE" :
docker logs -f oracle-free
```

This starts Oracle Free 23ai on `localhost:1521`, service `FREEPDB1`, with `SYSTEM/OraclePwd123` and auto-creates `APPUSER` (see `docker-compose.yml`). If you use your own Oracle instead, run `scripts/oracle-init.sql` as SYSTEM.

## Step 2 — Install Vault locally

```bash
brew tap hashicorp/tap
brew install hashicorp/tap/vault
vault --version
```

## Step 3 — Install the Vault Oracle database plugin

Oracle is not built into Vault; it ships as a separate plugin that also needs the Oracle Instant Client libraries.

**3a. Oracle Instant Client (Basic package)**

Download the *Basic* package for your Mac (ARM64 for Apple Silicon) from Oracle's Instant Client downloads page, unzip it, e.g. to `~/oracle/instantclient_23_3`, then:

```bash
export DYLD_LIBRARY_PATH=~/oracle/instantclient_23_3:$DYLD_LIBRARY_PATH
```

(Add that line to `~/.zshrc` too. On first run macOS Gatekeeper may block the libs — allow them in System Settings → Privacy & Security, or run `xattr -dr com.apple.quarantine ~/oracle/instantclient_23_3`.)

**3b. Vault Oracle plugin binary**

Download `vault-plugin-database-oracle` for `darwin_arm64` (Apple Silicon) or `darwin_amd64` (Intel) from https://releases.hashicorp.com/vault-plugin-database-oracle/ , then:

```bash
mkdir -p ~/vault-plugins
unzip vault-plugin-database-oracle_*_darwin_arm64.zip -d ~/vault-plugins
chmod +x ~/vault-plugins/vault-plugin-database-oracle
xattr -dr com.apple.quarantine ~/vault-plugins
```

## Step 4 — Start Vault (dev mode) and configure rotation

**Terminal 1** — start the Vault dev server with the plugin directory (dev mode auto-registers plugins found there):

```bash
export DYLD_LIBRARY_PATH=~/oracle/instantclient_23_3:$DYLD_LIBRARY_PATH
vault server -dev -dev-root-token-id=root -dev-plugin-dir=$HOME/vault-plugins
```

**Terminal 2** — configure the database secrets engine and the 5-minute static role:

```bash
export VAULT_ADDR=http://127.0.0.1:8200
export VAULT_TOKEN=root
./scripts/vault-setup.sh
```

The script enables the `database` engine, points it at Oracle as `SYSTEM`, and creates static role `oracle-static` with `rotation_period=300`. Vault rotates `APPUSER`'s password immediately, then every 5 minutes forever.

Verify anytime:

```bash
vault read database/static-creds/oracle-static
```

## Step 5 — Run the app

```bash
gradle bootRun        # or ./gradlew bootRun if you generated the wrapper
```

Then:

```bash
curl http://localhost:8080/hello
```

```json
{
  "message": "Hello World from Spring Boot + Oracle + Vault!",
  "oracleTime": "2026-07-05 14:32:10",
  "connectedAsDbUser": "APPUSER"
}
```

Now watch the console. Within 5 minutes you'll see the `*** PASSWORD ROTATED BY VAULT ***` block with the timestamp, old password, and new password — and `/hello` keeps working because the pool credentials are hot-swapped.

## VS Code

Open the folder in VS Code with the **Extension Pack for Java** + **Gradle for Java** extensions installed. VS Code picks up the Gradle build automatically; run `VaultPocApplication` from the Run/Debug view or use the built-in terminal with `gradle bootRun`.

## Configuration knobs (`src/main/resources/application.yml`)

| Property | Default | Meaning |
|---|---|---|
| `app.vault.uri` | `http://127.0.0.1:8200` | Vault address |
| `app.vault.token` | `root` | Dev root token (PoC only) |
| `app.vault.static-creds-path` | `database/static-creds/oracle-static` | Where the app reads creds |
| `app.datasource.url` | `jdbc:oracle:thin:@//localhost:1521/FREEPDB1` | Oracle JDBC URL |
| `app.rotation.poll-interval-ms` | `30000` | How often the app checks Vault |

The 5-minute rotation itself lives in Vault (`rotation_period=300` in `scripts/vault-setup.sh`), not in the app.

## ⚠️ PoC disclaimers

- **Logging passwords is intentionally done here to prove rotation works. Never do this in any real environment.**
- Root token + dev-mode Vault (in-memory, unsealed) are for local demos only. Real deployments use AppRole/Kubernetes auth, TLS, and audit devices.

## Project layout

```
├── build.gradle / settings.gradle      Gradle, Spring Boot 3.5, Java 21
├── docker-compose.yml                  Local Oracle Free 23ai
├── scripts/
│   ├── oracle-init.sql                 Creates APPUSER (if not using compose)
│   └── vault-setup.sh                  Configures Vault: rotate every 5 min
└── src/main/java/com/tafere/vaultpoc/
    ├── VaultPocApplication.java        @SpringBootApplication + @EnableScheduling
    ├── config/VaultConfig.java         VaultTemplate (token auth)
    ├── config/DataSourceConfig.java    Hikari pool built from Vault creds
    ├── service/VaultDbCredentialsService.java   Reads static creds from Vault
    ├── service/PasswordRotationMonitor.java     Detects rotation, logs, hot-swaps
    └── web/HelloController.java        GET /hello (proves DB connectivity)
```
# spring-vault-oracle-poc
