#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")/.."
umask 077
mkdir -p .secrets
chmod 700 .secrets

private=.secrets/jwt-private.pem
public=.secrets/jwt-public.pem

if [ ! -e "$private" ]; then
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$private"
fi
if [ ! -e "$public" ]; then
    openssl pkey -in "$private" -pubout -out "$public"
fi

# Docker binds the individual files into a non-root container. The host parent
# directory restricts access to the local owner.
chmod 644 "$private" "$public"
