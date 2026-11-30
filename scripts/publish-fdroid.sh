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

# Provide the real app icon for F-Droid and the web showcase
mkdir -p "$FDROID_DIR/repo/icons" "$PAGES_REPO_DIR/fdroid/repo/icons"
if [[ -f "$ROOT_DIR/app/src/main/res/drawable/ic_game_logo.png" ]]; then
  cp "$ROOT_DIR/app/src/main/res/drawable/ic_game_logo.png" "$FDROID_DIR/repo/icons/${APP_ID}.png"
fi

# Favicon and repository icon
if [[ -f "$ROOT_DIR/fdroid-assets/favicon.png" ]]; then
  cp "$ROOT_DIR/fdroid-assets/favicon.png" "$PAGES_REPO_DIR/favicon.png"
  cp "$ROOT_DIR/fdroid-assets/favicon.png" "$FDROID_DIR/repo/icons/icon.png"
fi
if [[ -f "$ROOT_DIR/fdroid-assets/favicon.ico" ]]; then
  cp "$ROOT_DIR/fdroid-assets/favicon.ico" "$PAGES_REPO_DIR/favicon.ico"
fi

cat > "$FDROID_DIR/config.yml" <<EOF
sdk_path: "$ANDROID_HOME"
repo_url: "$FDROID_REPO_URL"
repo_name: "Apps"
repo_description: "Personal F-Droid repository for Android games and apps."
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

# Generate/regenerate a dynamic, modern web showcase page at https://cobrasanjay1.github.io/apps/
# that lists all apps with direct APK download buttons, version info, QR code, and one-tap F-Droid install link.
python3 - <<'PYEOF' "$PAGES_REPO_DIR" "$FDROID_REPO_URL"
import json, os, sys, html, urllib.parse

pages_dir = sys.argv[1]
repo_url = sys.argv[2]
index_file = os.path.join(pages_dir, "fdroid", "repo", "index-v1.json")

apps_data = []
if os.path.exists(index_file):
    try:
        with open(index_file, "r", encoding="utf-8") as f:
            data = json.load(f)
            apps = data.get("apps", [])
            packages = data.get("packages", {})
            for a in apps:
                pkg_name = a.get("packageName", "")
                pkgs = packages.get(pkg_name, [])
                latest_pkg = pkgs[0] if pkgs else {}
                # Determine icon filename: prefer specific package icon if present
                chosen_icon = f"{pkg_name}.png" if os.path.exists(os.path.join(pages_dir, "fdroid", "repo", "icons", f"{pkg_name}.png")) else (a.get("icon") or "icon.png")
                apps_data.append({
                    "name": a.get("name", pkg_name),
                    "summary": a.get("summary", ""),
                    "description": a.get("description", ""),
                    "package": pkg_name,
                    "versionName": a.get("suggestedVersionName") or latest_pkg.get("versionName") or "",
                    "versionCode": a.get("suggestedVersionCode") or latest_pkg.get("versionCode") or "",
                    "apkName": latest_pkg.get("apkName", ""),
                    "size": latest_pkg.get("size", 0),
                    "icon": chosen_icon
                })
    except Exception as e:
        print(f"Warning: could not parse index-v1.json: {e}", file=sys.stderr)

app_cards_html = ""
for app in apps_data:
    apk_url = f"fdroid/repo/{urllib.parse.quote(app['apkName'])}" if app['apkName'] else "#"
    icon_url = f"fdroid/repo/icons/{urllib.parse.quote(app['icon'])}" if app.get('icon') else "fdroid/repo/icons/icon.png"
    size_mb = f"{app['size'] / (1024*1024):.1f} MB" if app.get('size') else ""
    version_tag = f"v{html.escape(str(app['versionName']))} ({html.escape(str(app['versionCode']))})" if app['versionName'] else ""
    desc_html = html.escape(app['summary'] or app['description']).replace("\n", "<br>")

    app_cards_html += f"""
      <article class="card">
        <div class="card-header">
          <img src="{icon_url}" alt="{html.escape(app['name'])} icon" class="app-icon" onerror="this.onerror=null;this.src='fdroid/repo/icons/icon.png'">
          <div class="app-info">
            <h2>{html.escape(app['name'])}</h2>
            <div class="meta">
              <span class="badge">{version_tag}</span>
              <span class="badge secondary">{html.escape(app['package'])}</span>
              {f'<span class="badge size">{size_mb}</span>' if size_mb else ''}
            </div>
          </div>
        </div>
        <p class="description">{desc_html}</p>
        <div class="card-actions">
          <a href="{apk_url}" class="btn btn-primary" download>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            Download APK
          </a>
          <a href="fdroidrepos://{repo_url.replace('https://', '').rstrip('/')}" class="btn btn-secondary">
            Open in F-Droid
          </a>
        </div>
      </article>
    """

if not app_cards_html:
    app_cards_html = "<p class='empty'>No apps published yet.</p>"

clean_repo_url = repo_url.rstrip('/')
fdroid_scheme_url = f"fdroidrepos://{clean_repo_url.replace('https://', '')}"
qr_code_url = f"https://api.qrserver.com/v1/create-qr-code/?size=180x180&data={urllib.parse.quote(repo_url)}"

full_html = f"""<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Apps - Android Apps & Games</title>
  <meta name="description" content="Personal Android apps and games repository. Install via F-Droid or download APKs directly.">
  <link rel="icon" type="image/png" href="favicon.png">
  <link rel="icon" type="image/x-icon" href="favicon.ico">
  <link rel="apple-touch-icon" href="favicon.png">
  <style>
    :root {{
      --bg: #0d1117;
      --card-bg: #161b22;
      --border: #30363d;
      --text: #f0f6fc;
      --text-muted: #8b949e;
      --primary: #238636;
      --primary-hover: #2ea043;
      --accent: #58a6ff;
      --badge-bg: #21262d;
    }}
    * {{ box-sizing: border-box; margin: 0; padding: 0; }}
    body {{
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
      background: var(--bg);
      color: var(--text);
      line-height: 1.5;
      padding: 32px 16px;
    }}
    .container {{
      max-width: 840px;
      margin: 0 auto;
    }}
    header {{
      text-align: center;
      margin-bottom: 36px;
    }}
    header h1 {{
      font-size: 2.2rem;
      font-weight: 800;
      letter-spacing: -0.5px;
      margin-bottom: 8px;
    }}
    header p {{
      color: var(--text-muted);
      font-size: 1.1rem;
    }}
    .repo-banner {{
      background: var(--card-bg);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 24px;
      margin-bottom: 36px;
      display: flex;
      flex-wrap: wrap;
      gap: 20px;
      align-items: center;
      justify-content: space-between;
    }}
    .repo-banner-text {{
      flex: 1 1 340px;
    }}
    .repo-banner-text h3 {{
      font-size: 1.15rem;
      margin-bottom: 6px;
      display: flex;
      align-items: center;
      gap: 8px;
    }}
    .repo-url-box {{
      background: #0d1117;
      border: 1px solid var(--border);
      border-radius: 6px;
      padding: 10px 14px;
      font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
      font-size: 0.9rem;
      color: var(--accent);
      word-break: break-all;
      margin-top: 10px;
      user-select: all;
    }}
    .qr-container {{
      text-align: center;
    }}
    .qr-container img {{
      border-radius: 8px;
      background: white;
      padding: 6px;
      display: block;
      margin-bottom: 6px;
    }}
    .qr-container span {{
      font-size: 0.75rem;
      color: var(--text-muted);
    }}
    .section-title {{
      font-size: 1.35rem;
      font-weight: 700;
      margin-bottom: 18px;
      padding-bottom: 8px;
      border-bottom: 1px solid var(--border);
    }}
    .cards-grid {{
      display: grid;
      gap: 20px;
    }}
    .card {{
      background: var(--card-bg);
      border: 1px solid var(--border);
      border-radius: 12px;
      padding: 20px;
      display: flex;
      flex-direction: column;
      gap: 14px;
    }}
    .card-header {{
      display: flex;
      gap: 16px;
      align-items: center;
    }}
    .app-icon {{
      width: 68px;
      height: 68px;
      border-radius: 16px;
      background: var(--badge-bg);
      object-fit: cover;
      flex-shrink: 0;
    }}
    .app-info h2 {{
      font-size: 1.3rem;
      margin-bottom: 4px;
    }}
    .meta {{
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
    }}
    .badge {{
      display: inline-block;
      font-size: 0.75rem;
      padding: 2px 8px;
      border-radius: 12px;
      background: #1f6feb22;
      color: #58a6ff;
      border: 1px solid #1f6feb44;
      font-family: ui-monospace, monospace;
    }}
    .badge.secondary {{
      background: var(--badge-bg);
      color: var(--text-muted);
      border-color: var(--border);
    }}
    .badge.size {{
      background: #23863622;
      color: #3fb950;
      border-color: #23863644;
    }}
    .description {{
      color: var(--text-muted);
      font-size: 0.95rem;
    }}
    .card-actions {{
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-top: 4px;
    }}
    .btn {{
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 9px 18px;
      border-radius: 8px;
      text-decoration: none;
      font-size: 0.92rem;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.15s ease;
    }}
    .btn-primary {{
      background: var(--primary);
      color: #fff;
    }}
    .btn-primary:hover {{
      background: var(--primary-hover);
    }}
    .btn-secondary {{
      background: var(--badge-bg);
      color: var(--text);
      border: 1px solid var(--border);
    }}
    .btn-secondary:hover {{
      background: #30363d;
    }}
    footer {{
      text-align: center;
      margin-top: 48px;
      font-size: 0.85rem;
      color: var(--text-muted);
    }}
  </style>
</head>
<body>
  <div class="container">
    <header>
      <h1>Apps</h1>
      <p>Android games and apps catalog &mdash; install with F-Droid or download APK directly.</p>
    </header>

    <section class="repo-banner">
      <div class="repo-banner-text">
        <h3>
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="8" rx="2"/><rect x="2" y="14" width="20" height="8" rx="2"/><line x1="6" y1="6" x2="6.01" y2="6"/><line x1="6" y1="18" x2="6.01" y2="18"/></svg>
          F-Droid Repository URL
        </h3>
        <p style="font-size: 0.9rem; color: var(--text-muted);">
          Add this repository in F-Droid for automated background updates and verified releases:
        </p>
        <div class="repo-url-box">{html.escape(repo_url)}</div>
        <div style="margin-top: 14px;">
          <a href="{fdroid_scheme_url}" class="btn btn-secondary" style="font-size: 0.85rem; padding: 6px 14px;">
            + Add to F-Droid App
          </a>
        </div>
      </div>
      <div class="qr-container">
        <img src="{qr_code_url}" alt="F-Droid Repo QR Code" width="130" height="130">
        <span>Scan in F-Droid</span>
      </div>
    </section>

    <main>
      <h2 class="section-title">Available Applications</h2>
      <div class="cards-grid">
        {app_cards_html}
      </div>
    </main>

    <footer>
      <p>Hosted on GitHub Pages &bull; Releases signed with custom private keys</p>
    </footer>
  </div>
</body>
</html>
"""

with open(os.path.join(pages_dir, "index.html"), "w", encoding="utf-8") as f:
    f.write(full_html)
print("Updated index.html showcase on GitHub Pages.")
PYEOF

(
  cd "$PAGES_REPO_DIR"
  git config user.name "github-actions[bot]"
  git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
  git add -A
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
