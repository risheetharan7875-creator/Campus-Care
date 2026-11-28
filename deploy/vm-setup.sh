#!/bin/sh
# Runs once on the Oracle Cloud Always Free VM after the user has created the
# instance, attached the block volume, opened ports 80/443 and pointed DNS at it.
#
# Usage (from the repository root on the VM):
#   sudo sh deploy/vm-setup.sh campuscare.example.com you@example.com
#
# The AI key is typed interactively with echo disabled. It is never printed,
# passed as an argument or stored in Git. To exercise AI fallback, press Enter
# at the prompt instead.

set -eu

if [ "$#" -ne 2 ]; then
    echo "Usage: sudo sh deploy/vm-setup.sh <public-hostname> <letsencrypt-email>" >&2
    exit 1
fi

HOST="$1"
EMAIL="$2"
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"

if [ "$(id -u)" -ne 0 ]; then
    echo "Run this script with sudo or as root." >&2
    exit 1
fi
if [ ! -f deploy/docker-compose.yml ] || [ ! -f Dockerfile ]; then
    echo "Run the script from a full CampusCare checkout." >&2
    exit 1
fi

printf 'Gemini free-tier API key (hidden; Enter enables AI fallback): '
if stty -echo 2>/dev/null; then
    read -r AI_KEY
    stty echo 2>/dev/null
else
    read -r AI_KEY
fi
printf '\n'

# Install Docker Engine and the Compose plugin on Ubuntu/Debian images.
if ! command -v docker >/dev/null 2>&1; then
    apt-get update
    apt-get install -y ca-certificates curl git
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
        -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
    CODENAME=$(. /etc/os-release && printf '%s' "$VERSION_CODENAME")
    printf 'deb [arch=%s signed-by=/etc/apt/keyrings/docker.asc] %s %s stable\n' \
        "$(dpkg --print-architecture)" \
        "https://download.docker.com/linux/ubuntu" "$CODENAME" \
        > /etc/apt/sources.list.d/docker.list
    apt-get update
    apt-get install -y docker-ce docker-ce-cli containerd.io \
        docker-buildx-plugin docker-compose-plugin
    systemctl enable --now docker
fi

# All application records must live on the attached Always Free block volume,
# not on the VM's root filesystem. The user mounts it at /mnt/campuscare first.
STATE_DIR=${CAMPUSCARE_STATE_DIR:-/mnt/campuscare}
if ! mountpoint -q "$STATE_DIR"; then
    echo "ERROR: $STATE_DIR is not a mount point." >&2
    echo "Attach and mount the Always Free block volume there first." >&2
    exit 1
fi
mkdir -p "$STATE_DIR/data" "$STATE_DIR/reports"

# Protected host secret file; never tracked by Git.
umask 077
{
    printf 'CAMPUSCARE_HOST=%s\n' "$HOST"
    printf 'CAMPUSCARE_STATE_DIR=%s\n' "$STATE_DIR"
    printf 'CADDY_EMAIL=%s\n' "$EMAIL"
    printf '%s\n' 'CAMPUSCARE_UPSTREAM=127.0.0.1:8080'
    printf 'AI_API_KEY=%s\n' "$AI_KEY"
    printf '%s\n' 'AI_ENDPOINT=https://generativelanguage.googleapis.com/v1beta/openai/chat/completions'
    printf '%s\n' 'AI_MODEL=gemini-3.5-flash-lite'
    printf '%s\n' 'PORT=8080'
    printf '%s\n' 'BIND_HOST=127.0.0.1'
    printf '%s\n' 'DATA_DIR=data'
    printf '%s\n' 'REQUEST_TIMEOUT_MS=10000'
} > deploy/deploy.env
chmod 600 deploy/deploy.env

echo "Starting CampusCare and Caddy..."
docker compose -f deploy/docker-compose.yml up -d --build

echo "Waiting for public HTTPS health check (DNS must already point here)..."
i=0
while [ "$i" -lt 30 ]; do
    if curl -fsS "https://$HOST/api/health" >/dev/null 2>&1; then
        echo "Public health check passed: https://$HOST/api/health"
        exit 0
    fi
    i=$((i + 1))
    sleep 2
done

echo "Health check did not pass yet. Check: DNS, security list 80/443," >&2
echo "docker compose logs, and Caddy certificate issuance." >&2
exit 1
