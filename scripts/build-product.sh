#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Execute from the integrated vendor/reign checkout on a trusted, dedicated build host.
set -eo pipefail
reign_dir=$(cd "$(dirname "$0")/.." && pwd -P)
cd "$reign_dir/../.."
[[ "$reign_dir" == "$PWD/vendor/reign" && -f .repo/reign.xml && -f build/envsetup.sh ]] ||
    { echo 'Execute dentro de vendor/reign na árvore integral do sync.sh.' >&2; exit 2; }
case "${1:-}" in
    fogos) reign_device=fogos; reign_arch=aarch64-linux-android; reign_options=() ;;
    virtual) reign_device=cf_phone_x86_64; reign_arch=x86_64-linux-android; reign_options=(--virtual-only) ;;
    *) echo 'Uso: bash vendor/reign/scripts/build-product.sh virtual|fogos' >&2; exit 2 ;;
esac
reign_sdk=${ANDROID_HOME:?Configure ANDROID_HOME para validar os APKs}
[[ -x "$reign_sdk/build-tools/35.0.0/apksigner" && -x "$reign_sdk/build-tools/35.0.0/aapt" ]]
reign_scripts="$reign_dir/scripts"
reign_evidence=$(mktemp -d "$PWD/.repo/reign-check.XXXXXXXX")
echo "Relatórios em $reign_evidence"
python3 "$reign_scripts/sources.py" verify .repo/reign.xml --tree "$PWD" --full-heads "$reign_evidence/heads.json"
# Reverse pre-check only. Never modify repositories from the build command.
python3 "$reign_scripts/integrate.py" "$PWD" "${reign_options[@]}" --undo
if [[ -d vendor/reign-local/apps ]]; then
    python3 "$reign_scripts/lineage_apps.py" vendor/reign-local/apps > "$reign_evidence/lineage-input.json"
fi
if [[ $reign_device == fogos ]]; then
    python3 "$reign_scripts/kernel.py" --kernel-src kernel/motorola/sm6375
    python3 "$reign_scripts/fogos_vendor.py" device/motorola --vendor vendor/motorola > "$reign_evidence/vendor.json"
    for device in fogos sm6375-common; do
        test -s "vendor/motorola/$device/$device-vendor.mk"
        test -f "vendor/motorola/$device/BoardConfigVendor.mk"
        test -s "vendor/motorola/$device/Android.bp"
    done
    reign_expected=${REIGN_AVB_SHA256:?Defina a impressão SHA-256 da chave pública AVB autorizada}
    [[ "$reign_expected" =~ ^[a-f0-9]{64}$ ]] || exit 2
    test -s vendor/reign-local/avb.mk
fi
# Keep Android build system variables separate from our shell's checks.
(
    set +eo pipefail
    # Ignore a previous Android shell and never auto-select its last product.
    unset TOP ANDROID_BUILD_TOP TARGET_PRODUCT TARGET_RELEASE TARGET_BUILD_VARIANT LINEAGE_BUILD
    export USE_LEFTOVERS=0
    # The Lineage genrule copies a tree-relative path. A fresh path per run
    # invalidates the command even when the old ZIP was cached by Ninja.
    reign_animation=${REIGN_BOOT_ANIMATION-1}
    case "$reign_animation" in
        0) unset TARGET_BOOTANIMATION ;;
        1)
            mkdir -p vendor/reign/out || exit 1
            animation_dir=$(mktemp -d vendor/reign/out/boot.XXXXXXXX) || exit 1
            reign_zip="$animation_dir/bootanimation.zip"
            export TARGET_BOOTANIMATION="$reign_zip"
            java -Djava.awt.headless=true "$reign_scripts/BootAnimation.java" "$reign_zip" || exit 1
            sha256sum "$reign_zip" > "$reign_evidence/animation.sha256" || exit 1
            ;;
        *) echo 'REIGN_BOOT_ANIMATION aceita somente 0 ou 1.' >&2; exit 2 ;;
    esac
    # shellcheck disable=SC1091
    source build/envsetup.sh || exit 1
    [[ "$ANDROID_BUILD_TOP" == "${reign_dir%/vendor/reign}" ]] || exit 1
    # Pinned LineageOS lunch invokes roomservice, which can sync over a verified
    # checkout on product errors. Use the same selection without that fallback.
    # shellcheck disable=SC1091
    source vendor/lineage/vars/aosp_target_release || exit 1
    [[ -n "$aosp_target_release" ]] || exit 1
    check_product "lineage_$reign_device" "$aosp_target_release" || exit 1
    _lunch_meat "lineage_$reign_device" "$aosp_target_release" userdebug || exit 1
    [[ "$TARGET_PRODUCT" == "lineage_$reign_device" && "$TARGET_BUILD_VARIANT" == userdebug &&
       "$TARGET_RELEASE" == "$aosp_target_release" && -n "$ANDROID_PRODUCT_OUT" ]] || exit 1
    if [[ $reign_device == fogos ]]; then
        [[ "$(build/soong/soong_ui.bash --dumpvar-mode BOARD_AVB_ENABLE)" == true &&
           "$(build/soong/soong_ui.bash --dumpvar-mode BOARD_AVB_ALGORITHM)" == SHA256_RSA4096 &&
           "$(build/soong/soong_ui.bash --dumpvar-mode BOARD_AVB_VBMETA_SYSTEM_ALGORITHM)" == SHA256_RSA4096 ]] || exit 1
        key=$(build/soong/soong_ui.bash --dumpvar-mode BOARD_AVB_KEY_PATH) || exit 1
        [[ "$key" == /* && -f "$key" && "$(realpath -e "$key")" == "$key" &&
           "$key" != "$ANDROID_BUILD_TOP/"* && "$key" == "$(build/soong/soong_ui.bash --dumpvar-mode BOARD_AVB_VBMETA_SYSTEM_KEY_PATH)" ]] || exit 1
        python3 external/avb/avbtool.py extract_public_key --key "$key" --output "$reign_evidence/avb.pub" || exit 1
        [[ "$(wc -c < "$reign_evidence/avb.pub")" -eq 1032 ]] || exit 1
        echo "$reign_expected  $reign_evidence/avb.pub" | sha256sum -c - || exit 1
    fi
    m ReignLauncher ReignMonitor reignctl || exit 1
    m || exit 1
    if [[ $reign_animation == 1 ]]; then
        sha256sum -c "$reign_evidence/animation.sha256" || exit 1
        python3 "$reign_scripts/check_boot_animation.py" "$reign_zip" "$ANDROID_PRODUCT_OUT" || exit 1
    fi
    m target-files-package || exit 1
    if [[ $reign_animation == 1 ]]; then
        # _lunch_meat selects TARGET_BUILD_TYPE=release even for userdebug.
        reign_target_files="$ANDROID_PRODUCT_OUT/obj/PACKAGING/target_files_intermediates/$TARGET_PRODUCT-target_files.zip"
        sha256sum -c "$reign_evidence/animation.sha256" || exit 1
        python3 "$reign_scripts/check_boot_animation.py" "$reign_zip" "$ANDROID_PRODUCT_OUT" \
            --target-files "$reign_target_files" || exit 1
    fi
    ANDROID_HOME="$reign_sdk" bash "$reign_scripts/check-product-out.sh" "$ANDROID_PRODUCT_OUT" "$reign_arch" || exit 1
    if [[ $reign_device == fogos ]]; then
        python3 "$reign_scripts/fogos_images.py" "$ANDROID_PRODUCT_OUT" \
            --avbtool external/avb/avbtool.py --root-key-sha256 "$reign_expected" \
            --system-key-sha256 "$reign_expected" > "$reign_evidence/avb.json" || exit 1
    fi
    if [[ -d vendor/reign-local/apps ]]; then
        ANDROID_HOME="$reign_sdk" python3 "$reign_scripts/lineage_apps.py" "$ANDROID_PRODUCT_OUT" \
            --product > "$reign_evidence/lineage-output.json" || exit 1
    fi
    echo "Produto de engenharia em $ANDROID_PRODUCT_OUT. Sem autorização de instalação."
)
