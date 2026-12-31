#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")/../.." && pwd)
version=${1:-$(tr -d '\r\n' < "$root/VERSION")}
commit=${2:-}
out=${3:-$root/dist}
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-(preview|alpha|beta|rc)(\.[0-9]+)?)?$ ]]
[[ -z "$commit" || "$commit" =~ ^[a-f0-9]{40}$ ]]
[[ $(uname -s) == Linux && $(uname -m) == x86_64 ]]
electron_version=45.8.3
tool_version=1.9.1
runtime_version=20251108
name="SimpleBacklog-$version-linux-x64"
mkdir -p "$out"
out=$(cd "$out" && pwd)
for asset in "$name.AppImage" "$name.tar.gz" "$name.AppImage.sha256" "$name.tar.gz.sha256"; do
  [[ ! -e "$out/$asset" ]] || { echo "Already exists: $asset" >&2; exit 1; }
done
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT

# Obtain the pinned upstream release asset and verify its published SHA-256.
fetch_asset(){
  local repo=$1 tag=$2 asset=$3 destination=$4 meta digest url
  meta=$(curl -fsSL --retry 3 "https://api.github.com/repos/$repo/releases/tags/$tag")
  digest=$(jq -er --arg name "$asset" '.assets[] | select(.name==$name) | .digest | select(type=="string" and test("^sha256:[0-9a-f]{64}$")) | sub("^sha256:";"")' <<< "$meta")
  url=$(jq -er --arg name "$asset" '.assets[] | select(.name==$name) | .browser_download_url' <<< "$meta")
  [[ "$url" == "https://github.com/$repo/releases/download/$tag/$asset" ]]
  curl -fsSL --retry 3 "$url" -o "$destination"
  printf '%s  %s\n' "$digest" "$destination" | sha256sum --check --status
}
fetch_asset electron/electron "v$electron_version" "electron-v$electron_version-linux-x64.zip" "$work/electron.zip"
fetch_asset AppImage/appimagetool "$tool_version" appimagetool-x86_64.AppImage "$work/appimagetool"
fetch_asset AppImage/type2-runtime "$runtime_version" runtime-x86_64 "$work/runtime"
appdir="$work/$name"
electron_dir="$appdir/usr/lib/simple-backlog"
app="$electron_dir/resources/app"
mkdir -p "$electron_dir" "$app/packaging/linux"
unzip -q "$work/electron.zip" -d "$electron_dir"
cp -a "$root/app" "$root/backend" "$app/"
printf '%s\n' "$version" > "$app/VERSION"
cp "$root/packaging/linux/main.cjs" "$root/packaging/linux/vault.cjs" "$app/packaging/linux/"
jq --arg v "$version" '.version=$v' "$root/packaging/linux/package.json" > "$app/package.json"
cp "$root/packaging/linux/AppRun" "$root/packaging/linux/simple-backlog.desktop" "$root/LICENSE" "$root/NOTICE.md" "$root/packaging/linux/LEIA-ME.txt" "$appdir/"
cp "$root/app/assets/app-icon.png" "$appdir/simple-backlog.png"
ln -s simple-backlog.png "$appdir/.DirIcon"
chmod +x "$appdir/AppRun" "$electron_dir/electron" "$work/appimagetool"
# Chromium sandbox remains enabled. Do not set the setuid bit inside portable archives.
chmod 0755 "$electron_dir/chrome-sandbox"
source_url=https://github.com/Canettieri/simple-backlog
[[ -z "$commit" ]] || source_url="$source_url/archive/$commit.zip"
cat > "$appdir/THIRD-PARTY-LINUX.txt" <<EOF
Simple Backlog source: $source_url
Electron $electron_version: https://github.com/electron/electron/tree/v$electron_version
Electron release and dependency versions: https://releases.electronjs.org/release/v$electron_version
Electron's original LICENSE and LICENSES.chromium.html are retained in usr/lib/simple-backlog/.
AppImage type2 runtime: https://github.com/AppImage/type2-runtime/tree/$runtime_version
Runtime source, build scripts and dependency references: https://github.com/AppImage/type2-runtime/releases/tag/$runtime_version
AppImage packaging tool (build only): https://github.com/AppImage/appimagetool/tree/$tool_version
EOF
test -s "$electron_dir/LICENSE"
test -s "$electron_dir/LICENSES.chromium.html"
curl -fsSL --retry 3 "https://raw.githubusercontent.com/AppImage/type2-runtime/$runtime_version/LICENSE" -o "$appdir/APPIMAGE-RUNTIME-LICENSE.txt"
# Smoke-test the real Electron distribution under a graphical test display.
timeout 90s xvfb-run -a "$appdir/AppRun" --self-test
tar -C "$work" -czf "$out/$name.tar.gz" "$name"
(cd "$work" && ./appimagetool --appimage-extract >/dev/null)
ARCH=x86_64 "$work/squashfs-root/AppRun" --runtime-file "$work/runtime" "$appdir" "$out/$name.AppImage"
chmod +x "$out/$name.AppImage"
# FUSE is not guaranteed on CI, so test the actual AppImage payload via extraction.
(cd "$work" && mv squashfs-root appimagetool-root && "$out/$name.AppImage" --appimage-extract >/dev/null && timeout 90s xvfb-run -a ./squashfs-root/AppRun --self-test)
(cd "$out" && sha256sum "$name.AppImage" > "$name.AppImage.sha256" && sha256sum "$name.tar.gz" > "$name.tar.gz.sha256")
echo "Linux packages verified: $out/$name.AppImage and $out/$name.tar.gz"
