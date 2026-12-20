# SPDX-License-Identifier: Apache-2.0
# Keep the base launcher and Quickstep available for recovery and recents.
PRODUCT_PACKAGES += ReignMonitor ReignLauncher reignctl

# Optional local import, only when the matching packages have been verified.
$(call inherit-product-if-exists, vendor/reign-local/apps/lineage-apps.mk)
