#!/usr/bin/env bash
# Use only in a dedicated Android workspace outside this repository.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd -P)
dir=${1:?Usage: scripts/sync.sh NEW_DIRECTORY [minimal|full]}
mode=${2:-minimal}
case "$mode" in
    full) ;;
    minimal) ;;
    *) exit 2 ;;
esac
mkdir -p "$dir"
cd "$dir"
[[ "$PWD" != "$here" && "$PWD" != "$here/"* ]] || exit 2
if [[ "$mode" == full ]]; then python3 "$here/scripts/preflight.py" --require-aosp; fi
python3 "$here/scripts/sources.py" check
git lfs version
mkdir -p "$here/out"
launcher="$here/out/repo"
curl --proto '=https' -fsSL --retry 3 https://storage.googleapis.com/git-repo-downloads/repo -o "$launcher"
echo "d5a78beb87231cadcab6cf40a4db7ea563db70e67a21c249c99090fed6b448a7  $launcher" | sha256sum -c -
chmod +x "$launcher"
manifest=8f999e214b9134cad51f34ff78ac62cb9c1db8a1
if [[ ! -d .repo ]]; then
    [[ -z "$(ls -A)" ]] || { echo 'Utilize uma pasta nova.' >&2; exit 1; }
    "$launcher" init -u https://github.com/LineageOS/android.git -b "$manifest" \
        --git-lfs --no-clone-bundle --repo-rev=v2.75
fi
test "$(git -C .repo/manifests rev-parse HEAD)" = "$manifest"
test "$(git -C .repo/repo rev-parse HEAD)" = 16f1a021f00cb62b8cc8b46e60b4a62060a37dac
mkdir -p .repo/local_manifests
for file in fogos.xml platform.xml; do
    if [[ -e ".repo/local_manifests/$file" ]]; then
        cmp "$here/manifests/$file" ".repo/local_manifests/$file"
    else
        cp "$here/manifests/$file" .repo/local_manifests/
    fi
done
"$launcher" manifest -o .repo/reign.xml
python3 "$here/scripts/sources.py" verify .repo/reign.xml
projects=()
if [[ "$mode" == minimal ]]; then
    projects=(device/motorola/fogos device/motorola/sm6375-common hardware/samsung_slsi/nfc
        hardware/motorola hardware/qcom-caf/common tools/extract-utils vendor/lineage
        packages/apps/Settings)
fi
"$launcher" sync -c --no-clone-bundle --no-tags -j2 "${projects[@]}"
python3 "$here/scripts/sources.py" verify .repo/reign.xml --tree "$PWD"
python3 "$here/scripts/integrate.py" "$PWD"
if [[ "$mode" == full ]]; then
    heads=".repo/reign-heads-$(date -u +%Y%m%dT%H%M%SZ)-$$.json"
    python3 "$here/scripts/sources.py" verify .repo/reign.xml --tree "$PWD" --full-heads "$heads"
fi
