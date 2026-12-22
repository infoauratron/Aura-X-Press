#!/bin/sh
# Prints the 11-character app signature hash that WhatsApp needs in the OTP template
# ("signature_hash"), the same way Google's SMS Retriever computes it.
# Usage:  sh whatsapp_signature_hash.sh auraxpress-release.jks auraxpress
#         (keystore file, key alias; you are asked for the keystore password)
KEYSTORE=${1:-auraxpress-release.jks}
ALIAS=${2:-auraxpress}
PACKAGE=com.auratron.auraxpress
CERT_HEX=$(keytool -exportcert -alias "$ALIAS" -keystore "$KEYSTORE" | xxd -p | tr -d "[:space:]")
printf "%s %s" "$PACKAGE" "$CERT_HEX" | sha256sum | tr -d "[:space:]-" | xxd -r -p | base64 | cut -c1-11
