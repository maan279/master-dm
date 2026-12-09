#!/usr/bin/env bash
# Creates Master DM's two private keys ONCE, stores them as GitHub secrets, and writes only the
# PUBLIC parts into the project. Run it from Termux inside the project folder, after the GitHub repo exists.
#   1) APK signing key    -> proves an APK / update really comes from you
#   2) Engine-bundle key  -> proves an engine update really comes from you
# The private keys never go into the repo or the app. A copy is kept in ~/masterdm-keys-backup:
# copy that folder somewhere safe (cloud drive, another device). Losing it means nobody can update old installs.
set -euo pipefail
cd "$(dirname "$0")/.."

for c in keytool openssl gh base64; do
  command -v "$c" >/dev/null || { echo "Missing '$c'. In Termux run: pkg install -y openjdk-17 openssl-tool gh coreutils"; exit 1; }
done
gh auth status >/dev/null 2>&1 || { echo "Run 'gh auth login' first."; exit 1; }
REPO="$(gh repo view --json nameWithOwner -q .nameWithOwner 2>/dev/null || true)"
[ -n "$REPO" ] || { echo "No GitHub repo here yet. Run: gh repo create master-dm --public --source=. --push"; exit 1; }

BK="$HOME/masterdm-keys-backup"
mkdir -p "$BK"; chmod 700 "$BK"
if [ -f "$BK/masterdm.keystore" ]; then
  echo "Keys already exist in $BK - reusing them (a new key would break updates for everyone)."
else
  PASS="$(openssl rand -hex 24)"
  keytool -genkeypair -keystore "$BK/masterdm.keystore" -storepass "$PASS" -keypass "$PASS" \
    -alias masterdm -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=Master DM, O=MaaNn"
  openssl ecparam -name prime256v1 -genkey -noout -out "$BK/bundle_key.pem"
  printf '%s' "$PASS" > "$BK/keystore_password.txt"
  chmod 600 "$BK"/*
fi
PASS="$(cat "$BK/keystore_password.txt")"

mkdir -p app/src/main/assets/official
openssl ec -in "$BK/bundle_key.pem" -pubout -out app/src/main/assets/official/bundle_pub.pem 2>/dev/null
FP="$(keytool -list -v -keystore "$BK/masterdm.keystore" -storepass "$PASS" -alias masterdm \
      | grep -m1 'SHA256:' | sed 's/.*SHA256:[ ]*//' | tr -d ': ' | tr 'A-F' 'a-f')"
[ ${#FP} -eq 64 ] || { echo "Could not read the certificate fingerprint."; exit 1; }
printf '%s\n' "$FP" > app/src/main/assets/official/cert_fp.txt

base64 -w0 "$BK/masterdm.keystore" | gh secret set MDM_KEYSTORE_B64 -R "$REPO"
printf '%s' "$PASS"                | gh secret set MDM_STORE_PASS    -R "$REPO"
gh secret set MDM_BUNDLE_KEY -R "$REPO" < "$BK/bundle_key.pem"

echo
echo "Done. Secrets stored in GitHub for $REPO."
echo "Your official APK fingerprint (SHA-256) is:"
echo "  $FP"
echo "BACK UP THIS FOLDER NOW: $BK"
echo "Next: git add -A && git commit -m 'Add public keys' && git push"
