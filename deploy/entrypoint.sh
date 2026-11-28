#!/bin/sh
# Generates campuscare's gitignored config.txt from protected environment
# values, then starts the Java server. Secret values are never echoed.
set -eu

# Removes CR/LF so a malformed environment value cannot inject extra config lines.
one_line() {
    printf '%s' "$1" | tr -d '\r\n'
}

API_KEY=$(one_line "${AI_API_KEY:-}")
AI_ENDPOINT=$(one_line "${AI_ENDPOINT:-}")
AI_MODEL=$(one_line "${AI_MODEL:-}")
TIMEOUT=$(one_line "${REQUEST_TIMEOUT_MS:-10000}")
BIND=$(one_line "${BIND_HOST:-127.0.0.1}")
PORT_VALUE=$(one_line "${PORT:-8080}")

case "$PORT_VALUE" in
    ''|*[!0-9]*) PORT_VALUE=8080 ;;
esac
case "$TIMEOUT" in
    ''|*[!0-9]*) TIMEOUT=10000 ;;
esac
case "$BIND" in
    ''|*[!a-zA-Z0-9_.:]*) BIND=127.0.0.1 ;;
esac

# dataDir is fixed to the mounted volume path; it is not client-controlled.
umask 077
{
    printf '%s\n' '# Generated at container start by deploy/entrypoint.sh. Do not commit.'
    printf 'apiKey=%s\n' "$API_KEY"
    printf 'aiEndpoint=%s\n' "$AI_ENDPOINT"
    printf 'aiModel=%s\n' "$AI_MODEL"
    printf 'serverPort=%s\n' "$PORT_VALUE"
    printf 'bindHost=%s\n' "$BIND"
    printf '%s\n' 'dataDir=data'
    printf 'requestTimeoutMs=%s\n' "$TIMEOUT"
} > config.txt
chmod 600 config.txt

echo "CampusCare configuration generated (key present: $([ -n "$API_KEY" ] && echo yes || echo no))."
exec java -cp build campuscare.Main "$@"
