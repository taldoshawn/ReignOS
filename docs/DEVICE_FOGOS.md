# Moto G34 5G · fogos

Escopo inicial XT2363-1, RETBR, 4 GB, informado pelo proprietário. A [ficha da variante 1](https://github.com/LineageOS/lineage_wiki/blob/ad1e73eba4c7d32e6ebb58215acf375069549f78/_data/devices/fogos_variant1.yml) lista XT2363-1 a XT2363-5, Snapdragon 695 SM6375, Adreno 619, LPDDR4X de 4 ou 8 GB, LCD 720 × 1600 a 120 Hz, Bluetooth 5.2 e bateria de 5.000 mAh. A ficha indica firmware Android 14/15 e inclusão de firmware nas atualizações. Não troque firmware com base apenas na versão. Canal, rádio, SKU e anti-rollback do telefone não foram consultados.

| Evidência | Resultado |
|---|---|
| [BoardConfig de fogos](https://github.com/LineageOS/android_device_motorola_fogos/blob/fcd0be731f83e5fb80e42be061d47b0d78f627ae/BoardConfig.mk) | Bootloader fogos, densidade 280, patch de boot/vendor 2026-11-01, rollback 36, lista própria de módulos e fragmento de kernel |
| [BoardConfig comum](https://github.com/LineageOS/android_device_motorola_sm6375-common/blob/ea3f75db6a3e037ed4286c0890ffb433072e0540/BoardConfigCommon.mk) | Plataforma holi, ARM64 e ABI secundária ARM, boot header v3, vendor ramdisk, recovery-as-boot, AVB, partições lógicas ext4 |
| [fstab](https://github.com/LineageOS/android_device_motorola_sm6375-common/blob/ea3f75db6a3e037ed4286c0890ffb433072e0540/rootdir/etc/fstab.qcom) | /data em F2FS com criptografia por arquivo, /metadata em ext4, zram0 com tamanho lógico de 75% da RAM |
| [OTA oficial examinada](ota-20261219.json) | API 37, patch de sistema 2026-12-01, 26 entradas de atualização, snapshots ativos, mot_dp_group contendo product, system, system_ext e vendor |
| [Imagens verificadas](../reign/updater/fogos.json) | boot e vendor_boot de 96 MiB cada, dtbo de 24 MiB, vbmeta de 8 KiB. Super físico de 5.905.580.032 bytes no BoardConfig, grupo lógico de 5.901.385.728 bytes |
| Kernel | O boot oficial de 19/12 contém a string 5.4.302-moto-gd38029118fc8. O SHA abreviado coincide com a fonte fixada. Não é prova de reprodutibilidade binária. |

**Divergências importantes.** A nightly de 05/12 aparece no catálogo. A instalação informada usa kernel gfeec2c26a8e3, KernelSU Next e possivelmente init_boot. O pacote analisado é de 19/12 e não declara init_boot. Nem a lista de payload nem o fstab representam uma tabela completa das partições físicas. A verificação da região, 3,55 GB disponíveis, slots individuais, bootloader, Vulkan, SELinux em execução e modificações locais permanece pendente. Nenhuma escrita ou leitura foi feita no aparelho.

A presença de firmware no payload (inclusive abl, xbl, modem e tz) torna insegura qualquer hipótese de que uma atualização modifique somente o Android. Ver [recuperação](RECOVERY.md) e [análise de AVB](AUDIT.md).
