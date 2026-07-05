-- Run as SYSTEM against FREEPDB1.
-- Creates the application user whose password Vault will rotate.
-- The starting password doesn't matter much: Vault rotates it immediately
-- when the static role is created.

CREATE USER APPUSER IDENTIFIED BY "StartPwd_123";
GRANT CONNECT, RESOURCE TO APPUSER;
ALTER USER APPUSER QUOTA UNLIMITED ON USERS;

-- Vault's Oracle plugin connects as SYSTEM (per scripts/vault-setup.sh)
-- and runs ALTER USER APPUSER IDENTIFIED BY "<new-random-password>";
