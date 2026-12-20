# Fontes e rastreabilidade

Desde a Prévia 2, a seleção mínima de fontes inclui também o [Settings](https://github.com/LineageOS/android_packages_apps_Settings/tree/3e01adbaf64049d4a67ee492739eed8257da0565). O manifesto continua com as mesmas 317 referências. O integrador exige o novo checkout em ambos os modos.

A referência inicial é [LineageOS/android em 8f999e2](https://github.com/LineageOS/android/tree/8f999e214b9134cad51f34ff78ac62cb9c1db8a1), branch lineage-24.0. O manifesto declara AOSP android-17.0.0_r1. Há também uma referência legada android-11.0.0_r46. O congelamento local abrange 312 extensões em [platform.xml](../manifests/platform.xml) e cinco projetos específicos em [fogos.xml](../manifests/fogos.xml). O resultado no Linux contém 1.246 projetos. Os demais apontam para tags AOSP ou SHA definidos pela base. Uma tag depende da confiança no servidor. Para registrar um build efetivo, guarde também o manifesto resolvido com repo manifest -r depois do sync completo e hashes dos insumos autorizados.

| Componente | Revisão / evidência |
|---|---|
| [fogos](https://github.com/LineageOS/android_device_motorola_fogos/tree/fcd0be731f83e5fb80e42be061d47b0d78f627ae) | fcd0be73. lineage.dependencies exige sm6375-common e hardware/samsung_slsi/nfc |
| [sm6375-common](https://github.com/LineageOS/android_device_motorola_sm6375-common/tree/ea3f75db6a3e037ed4286c0890ffb433072e0540) | ea3f75db. Depende de kernel/motorola/sm6375 e hardware/motorola |
| [Kernel](https://github.com/LineageOS/android_kernel_motorola_sm6375/tree/d38029118fc8af277fd95b6ad0b3c98609fc85e0) | d3802911. Kconfig, módulos e hardware em [KERNEL.md](KERNEL.md) |
| [Plataforma](https://github.com/LineageOS/android_vendor_lineage/tree/bfb09cb1a181a1ad928a7cd529886a3b70838861) | bfb09cb1. vars/aosp_target_release fornece cp2a. Produtos lineage_fogos e lineage_cf_phone_x86_64 |
| Qualcomm | holi é o TARGET_BOARD_PLATFORM. Conferir a seleção de HAL em hardware/qcom-caf/common, áudio/display de sm8350 e sepolicy_vndr/legacy-um com a árvore resolvida. A existência dos repositórios não comprova carga das HALs. |
| [Extract-utils](https://github.com/LineageOS/android_tools_extract-utils/tree/cb1891793d55bc15f1b5b0ee9a2490c819f60d0f) | cb189179. O script do aparelho usa o módulo comum, ajustes de dependências de bibliotecas e tratamento do firmware. |

As listas proprietary-files.txt de fogos e sm6375-common indicam fogos_g V1UGS35H.75-14-3-12 para blobs sem pin. O fingerprint nos metadados de 19/12 cita essa base Android 15. O SDK de destino da OTA é 37. Não há licença geral de republicação dos blobs Motorola e Qualcomm. Não foram importados para o Git, incluídos em artefatos ou substituídos por arquivos de outro aparelho. Em ambiente privado, conferir origem, hashes, extração, fixups, listas de firmware e licença individual antes de gerar vendor/motorola. A presença de um extrator de código aberto não autoriza redistribuição dos dados extraídos.

## Verificações

- `python3 scripts/sources.py check` confere formato, referências completas e grafo mínimo local.
- `python3 scripts/sources.py upstream` compara 13 caminhos críticos. A opção `--all` consulta todos os caminhos congelados. Divergências falham sem atualizar o lock.
- `python3 scripts/sources.py verify ARQUIVO_XML --tree RAIZ` verifica a composição Linux, HEADs do subconjunto mínimo e declarações de dependência. A aplicação dos patches também valida os HEADs de vendor/lineage e fogos. Não autentica o conteúdo de todas as árvores de trabalho.
- Antes de mudar a base, revisar os diffs, o patch de segurança, o mapa de partições e os hashes de kernel e OTA. Repetir os testes em uma nova pasta e registrar commits, resultados e licenças. Não trocar a branch de um único componente silenciosamente.

As [cinco listas verificadas](extraction-reference-20261219.json) incluem também FM e CarrierSettings. A exceção de 27 arquivos de Wi-Fi Display é indicada em [sm6375-common](https://github.com/LineageOS/android_device_motorola_sm6375-common/blob/ea3f75db6a3e037ed4286c0890ffb433072e0540/proprietary-files.txt#L842). Os [APKs opcionais](lineage-apps-20261219.json) foram identificados no product.img de 19/12. As definições de origem de [DeskClock](https://github.com/LineageOS/android_packages_apps_DeskClock/blob/f2a918d77ff90be2c18c4dfed8c09ab1b12781fb/Android.bp) e [ExactCalculator](https://github.com/LineageOS/android_packages_apps_ExactCalculator/blob/a1a30f2f2e40eb234b8ad50fda3d44ca69459c4a/Android.bp) orientam as dependências e substituições locais.
