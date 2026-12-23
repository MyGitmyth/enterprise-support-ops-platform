"""Generate a local-only development .env without overwriting existing secrets."""
from pathlib import Path
import os
import secrets

path = Path(".env")
try:
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
except FileExistsError:
    raise SystemExit(".env already exists; use the existing local configuration.")
with os.fdopen(fd, "w") as output:
    for key in ("OPS_JWT_SECRET", "OPS_DB_PASSWORD", "MYSQL_ROOT_PASSWORD", "OPS_DEMO_PASSWORD"):
        output.write(f"{key}={secrets.token_urlsafe(36)}\n")
print("Created private .env. For local login use analyst, viewer or admin and OPS_DEMO_PASSWORD from that file.")
