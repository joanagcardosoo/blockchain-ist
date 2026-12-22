#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
command -v openssl >/dev/null
users=(Alice BC Bob Charlie David Emma Fred Ginger Henry Iris)
for user in "${users[@]}"; do
  for f in "client/src/main/resources/${user}_priv.der" "node/src/main/resources/${user}_pub.der"; do
    if [[ -e "$f" ]]; then echo "Existing key detected; refusing to overwrite." >&2; exit 1; fi
  done
done
for f in sequencer/src/main/resources/sequencer_priv.der node/src/main/resources/sequencer_pub.der; do
  if [[ -e "$f" ]]; then echo "Existing key detected; refusing to overwrite." >&2; exit 1; fi
done
mkdir -p client/src/main/resources node/src/main/resources sequencer/src/main/resources
tmp="$(mktemp -d)"
trap 'rm -f -- "$tmp/key.pem"; rmdir -- "$tmp"' EXIT
make_pair() {
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$tmp/key.pem" 2>/dev/null
  openssl pkcs8 -topk8 -nocrypt -in "$tmp/key.pem" -outform DER -out "$1"
  openssl pkey -in "$tmp/key.pem" -pubout -outform DER -out "$2"
}
for user in "${users[@]}"; do
  make_pair "client/src/main/resources/${user}_priv.der" "node/src/main/resources/${user}_pub.der"
done
make_pair sequencer/src/main/resources/sequencer_priv.der node/src/main/resources/sequencer_pub.der
echo "Generated local demonstration key pairs."
