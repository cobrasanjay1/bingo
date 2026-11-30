#!/usr/bin/env bash
# Build, sign, index, and publish Bingo to the personal F-Droid repository.
# Works on Ubuntu locally and in GitHub Actions.
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
: "${ANDROID_KEYSTORE_PATH:?Set ANDROID_KEYSTORE_PATH}"
: "${ANDROID_KEYSTORE_PASSWORD:?Set ANDROID_KEYSTORE_PASSWORD}"
: "${ANDROID_KEY_ALIAS:?Set ANDROID_KEY_ALIAS}"
: "${ANDROID_KEY_PASSWORD:?Set ANDROID_KEY_PASSWORD}"
: "${FDROID_KEYSTORE_PATH:?Set FDROID_KEYSTORE_PATH}"
: "${FDROID_KEYSTORE_PASSWORD:?Set FDROID_KEYSTORE_PASSWORD}"
: "${FDROID_KEY_ALIAS:?Set FDROID_KEY_ALIAS}"
: "${FDROID_KEY_PASSWORD:?Set FDROID_KEY_PASSWORD}"
: "${FDROID_REPO_URL:?Set FDROID_REPO_URL}"
: "${PAGES_REPO_DIR:?Set PAGES_REPO_DIR}"

APP_ID="com.android.bingo"
BUILD_TOOLS_VERSION="${ANDROID_BUILD_TOOLS_VERSION:-$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' 2>/dev/null | sort -V | tail -n 1)}"
BUILD_TOOLS="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION"

for tool in "$BUILD_TOOLS/aapt" "$BUILD_TOOLS/zipalign" "$BUILD_TOOLS/apksigner"; do
  if [[ ! -x "$tool" ]]; then
    echo "Missing Android SDK build tool: $tool" >&2
    exit 1
  fi
done

for file in "$ANDROID_KEYSTORE_PATH" "$FDROID_KEYSTORE_PATH"; do
  if [[ ! -s "$file" ]]; then
    echo "Keystore not found: $file" >&2
    exit 1
  fi
done

if ! command -v fdroid >/dev/null 2>&1; then
  echo "fdroidserver is not installed. Install it with: sudo apt install fdroidserver" >&2
  exit 1
fi
if ! command -v rsync >/dev/null 2>&1; then
  echo "rsync is not installed. Install it with: sudo apt install rsync" >&2
  exit 1
fi

echo "==> Building Bingo release APK"
./gradlew --no-daemon :app:assembleRelease

UNSIGNED_APK="$(find app/build/outputs/apk/release -maxdepth 1 -type f -name '*unsigned.apk' -print -quit)"
if [[ -z "$UNSIGNED_APK" ]]; then
  echo "No unsigned release APK found under app/build/outputs/apk/release." >&2
  echo "This script expects app/build.gradle.kts to produce an unsigned release APK." >&2
  exit 1
fi

WORK_DIR="${FDROID_WORK_DIR:-${RUNNER_TEMP:-$HOME/.cache}/bingo-fdroid-work}"
SIGNED_DIR="$WORK_DIR/signed"
FDROID_DIR="$WORK_DIR/fdroid"
mkdir -p "$SIGNED_DIR" "$FDROID_DIR/repo" "$FDROID_DIR/metadata"

echo "==> Aligning and signing APK"
ALIGNED_APK="$SIGNED_DIR/bingo-aligned.apk"
SIGNED_APK="$SIGNED_DIR/bingo-release.apk"

"$BUILD_TOOLS/zipalign" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"
ANDROID_KEYSTORE_PATH="$ANDROID_KEYSTORE_PATH" \
ANDROID_KEYSTORE_PASSWORD="$ANDROID_KEYSTORE_PASSWORD" \
ANDROID_KEY_ALIAS="$ANDROID_KEY_ALIAS" \
ANDROID_KEY_PASSWORD="$ANDROID_KEY_PASSWORD" \
"$BUILD_TOOLS/apksigner" sign \
  --ks "$ANDROID_KEYSTORE_PATH" \
  --ks-key-alias "$ANDROID_KEY_ALIAS" \
  --ks-pass env:ANDROID_KEYSTORE_PASSWORD \
  --key-pass env:ANDROID_KEY_PASSWORD \
  --out "$SIGNED_APK" \
  "$ALIGNED_APK"

"$BUILD_TOOLS/apksigner" verify --verbose "$SIGNED_APK"

BADGING="$("$BUILD_TOOLS/aapt" dump badging "$SIGNED_APK")"
PACKAGE_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -n 1)"
VERSION_CODE="$(printf '%s\n' "$BADGING" | sed -n "s/^package:.*versionCode='\([^']*\)'.*/\1/p" | head -n 1)"
VERSION_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package:.*versionName='\([^']*\)'.*/\1/p" | head -n 1)"

if [[ "$PACKAGE_NAME" != "$APP_ID" ]]; then
  echo "Unexpected application ID: '$PACKAGE_NAME' (expected '$APP_ID')." >&2
  exit 1
fi
if [[ ! "$VERSION_CODE" =~ ^[0-9]+$ ]]; then
  echo "Could not read a numeric versionCode from the APK." >&2
  exit 1
fi

echo "==> Preparing F-Droid binary repository for $APP_ID $VERSION_NAME ($VERSION_CODE)"
mkdir -p "$PAGES_REPO_DIR/fdroid/repo"
# Preserve previously published APKs so existing installs can still obtain older versions.
rsync -a "$PAGES_REPO_DIR/fdroid/repo/" "$FDROID_DIR/repo/"

cp "$SIGNED_APK" "$FDROID_DIR/repo/${APP_ID}_${VERSION_CODE}.apk"
cp "$ROOT_DIR/fdroid-metadata/$APP_ID.yml" "$FDROID_DIR/metadata/$APP_ID.yml"

cat > "$FDROID_DIR/config.yml" <<EOF
sdk_path: "$ANDROID_HOME"
repo_url: "$FDROID_REPO_URL"
repo_name: "Bingo"
repo_description: "Personal binary repository for the Bingo Android game."
repo_keyalias: "$FDROID_KEY_ALIAS"
keystore: "$FDROID_KEYSTORE_PATH"
keystorepass: {env: FDROID_KEYSTORE_PASSWORD}
keypass: {env: FDROID_KEY_PASSWORD}
EOF
chmod 600 "$FDROID_DIR/config.yml"

(
  cd "$FDROID_DIR"
  fdroid update
)

echo "==> Syncing repository to GitHub Pages checkout"
mkdir -p "$PAGES_REPO_DIR/fdroid"
touch "$PAGES_REPO_DIR/.nojekyll"
rsync -a --delete "$FDROID_DIR/repo/" "$PAGES_REPO_DIR/fdroid/repo/"

if [[ ! -f "$PAGES_REPO_DIR/index.html" ]]; then
  cat > "$PAGES_REPO_DIR/index.html" <<'HTML'
<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Bingo F-Droid Repository</title>
</head>
<body>
  <main>
    <h1>Bingo</h1>
    <p>Personal F-Droid repository for the Bingo Android game.</p>
    <p>Add this repository in F-Droid:</p>
    <code>https://cobrasanjay1.github.io/bingo-fdroid-repo/fdroid/repo</code>
  </main>
</body>
</html>
HTML
fi

(
  cd "$PAGES_REPO_DIR"
  git config user.name "github-actions[bot]"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git add .nojekyll index.html fdroid/repo
  if git diff --cached --quiet; then
    echo "No repository changes to publish."
  else
    git commit -m "Publish Bingo $VERSION_NAME ($VERSION_CODE) to F-Droid"
    git push
  fi
)

echo
echo "Published Bingo $VERSION_NAME ($VERSION_CODE)."
echo "F-Droid repository: $FDROID_REPO_URL"
