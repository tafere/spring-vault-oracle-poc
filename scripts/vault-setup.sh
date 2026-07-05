#!/usr/bin/env bash
#
# Configures a locally-running Vault dev server to rotate the Oracle
# APPUSER password every 5 minutes using the database secrets engine
# with a STATIC ROLE.
#
# Prerequisites (see README.md):
#   - Vault dev server running with the Oracle plugin available
#   - Oracle running locally (docker gvenzl/oracle-free) with APPUSER created
#
# Usage:  ./scripts/vault-setup.sh
#
set -euo pipefail

export VAULT_ADDR="${VAULT_ADDR:-http://127.0.0.1:8200}"
export VAULT_TOKEN="${VAULT_TOKEN:-root}"

ORACLE_HOST="${ORACLE_HOST:-localhost}"
ORACLE_PORT="${ORACLE_PORT:-1521}"
ORACLE_SERVICE="${ORACLE_SERVICE:-FREEPDB1}"
ORACLE_ADMIN_USER="${ORACLE_ADMIN_USER:-system}"
ORACLE_ADMIN_PASSWORD="${ORACLE_ADMIN_PASSWORD:-OraclePwd123}"

ROTATION_PERIOD_SECONDS=300   # <-- rotate every 5 minutes

echo "==> Enabling database secrets engine"
vault secrets enable database 2>/dev/null || echo "    (already enabled)"

echo "==> Configuring Oracle connection (Vault connects as ${ORACLE_ADMIN_USER})"
vault write database/config/oracle \
    plugin_name="vault-plugin-database-oracle" \
    connection_url="{{username}}/{{password}}@//${ORACLE_HOST}:${ORACLE_PORT}/${ORACLE_SERVICE}" \
    allowed_roles="oracle-static" \
    username="${ORACLE_ADMIN_USER}" \
    password="${ORACLE_ADMIN_PASSWORD}"

echo "==> Creating static role: rotate APPUSER password every ${ROTATION_PERIOD_SECONDS}s"
vault write database/static-roles/oracle-static \
    db_name="oracle" \
    username="APPUSER" \
    rotation_period="${ROTATION_PERIOD_SECONDS}"

echo ""
echo "==> Done! Current credentials:"
vault read database/static-creds/oracle-static
echo ""
echo "Vault will now rotate APPUSER's Oracle password every 5 minutes."
echo "Start the app with:  gradle bootRun   (or ./gradlew bootRun)"
