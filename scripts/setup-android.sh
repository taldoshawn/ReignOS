#!/usr/bin/env bash
# Linux x86_64. Execute somente após aceitar as licenças Android e Corretto.
set -euo pipefail
cd "$(dirname "$0")/.."
test "$(uname -sm)" = 'Linux x86_64'
mkdir -p .sdk
cd .sdk
fetch() {
  local url=$1 digest=$2 dest=${1##*/}
  if [[ ! -f "$dest" ]]; then
    curl --proto '=https' --fail --location --retry 3 "$url" -o "$dest.part"
    mv "$dest.part" "$dest"
  fi
  echo "$digest  $dest" | sha256sum -c -
}
fetch https://dl.google.com/android/repository/platform-35_r02.zip 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0
fetch https://dl.google.com/android/repository/build-tools_r35_linux.zip bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88
fetch https://corretto.aws/downloads/resources/17.0.21.1.2/amazon-corretto-17.0.21.1.2-linux-x64.tar.gz d8a350b5988f58e6186ddc1db584af170e9d56862816d4a578e9570d85307e2c
mkdir -p platforms build-tools jdk
unzip -oq platform-35_r02.zip -d platforms
if [[ ! -d build-tools/35.0.0 ]]; then
  unzip -oq build-tools_r35_linux.zip -d build-tools
  mv build-tools/android-15 build-tools/35.0.0
fi
tar xzf amazon-corretto-17.0.21.1.2-linux-x64.tar.gz --strip-components=1 -C jdk
jdk/bin/javac -version
build-tools/35.0.0/aapt2 version
