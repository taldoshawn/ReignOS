# ReignOS · Prévia 1 para fogos

Esta entrega contém o código do projeto e as revisões necessárias para obter as fontes externas. O ZIP de fontes não é uma atualização, nem contém firmware, chaves ou imagens para instalar. Alvo de engenharia: Moto G34 5G XT2363-1 RETBR, SM6375, ARM64, LineageOS 24.0, Android 17. O produto continua sendo lineage_fogos. A identificação adicional do build não oficial é ReignOS-0.2-dev.

## Usar a revisão do GitHub

Um clone que já contenha esta prévia e um ZIP atual já incluem as alterações. Pule a aplicação da série nesses casos. O arquivo .patch da primeira entrega local é anterior às correções adicionais que foram validadas no GitHub. Use o histórico do repositório ou o ZIP atualizado para reproduzir a versão com os testes mais recentes. Invoque ambos os scripts de laboratório com Bash.

## Aplicar a série local original em um clone antigo

Use a cópia limpa da base 61afede5f1765a6760c74db9273a3a79cab7a5ac com identidade Git configurada. Mantenha o arquivo .patch ao lado do clone. O teste abaixo interrompe a aplicação se a base for outra ou houver alterações. Se usar o ZIP, pule este passo.

```sh
test "$(git rev-parse HEAD)" = 61afede5f1765a6760c74db9273a3a79cab7a5ac &&
  test -z "$(git status --porcelain)" &&
  git am ../ReignOS_Fogos_Preview1.patch
```

## Conferência local

Parta da pasta ReignOS. Para usar os comandos baseados em Git após extrair o ZIP, inicialize uma cópia local em uma pasta nova. Se preferir usar o histórico original, aplique a série de commits da entrega no clone correspondente. Não misture os dois métodos.

```sh
git init -b main
git add .
python3 scripts/audit.py --index
python3 scripts/sources.py check
python3 -m unittest discover -s tests
```

Para os APKs e a CLI, consulte [BUILD.md](../BUILD.md) e [CORE.md](CORE.md). As chaves dos APKs de teste são temporárias. A grade ou lista, os itens fixados e as correções manuais da biblioteca de jogos ficam nas preferências locais do Launcher. Toque em Jogos para filtrar, em Todos para voltar e mantenha um ícone pressionado para incluir ou remover. O Monitor exibe a frequência da tela em Hz, o nível de restrição térmica e o estado da economia de energia. Não altera as políticas do Android.

## Imagens de referência

Use o ambiente Python de BUILD.md com os pacotes de análise ext4 e LZ4. Reserve pelo menos 8 GiB livres para a OTA e as imagens de referência. A ferramenta avbtool.py vem do projeto external/avb, tag android-17.0.0_r1. SHA-256 usado no ensaio: 1aa6f2b462aa67aa3fdf488bee83ab517de8ad9d8228c7b45c35267ab2cf6781.

```sh
out/otaenv/bin/python scripts/ota.py --chain
out/otaenv/bin/python scripts/fogos_vendor.py ../android-check/device/motorola --reference out/ota
python3 scripts/fogos_images.py out/ota --avbtool ../android-full/external/avb/avbtool.py --reference
```

Os dois últimos comandos têm saída 1 na referência conhecida. O [inventário](extraction-reference-20261219.json) detecta dois arquivos finais diferentes dos hashes de extração. A [cadeia](avb-reference-20261219.json) passa na verificação da assinatura, dos hashes e das árvores de integridade. Falha na política local por flags 3 em vbmeta e RSA2048 em vbmeta_system. Os dois resultados devem ser examinados separadamente. Não use as imagens oficiais como partições de uma compilação modificada.

## Árvore Android dedicada

Use Linux x86_64 com recursos para o Android integral e espaço extra para artefatos. Faça o sync em uma pasta nova por produto. Execute os comandos a partir desta pasta de fontes. No ZIP, faça um commit local antes do git archive. Em um clone com a série aplicada, use o HEAD já atualizado. Não copie a pasta de trabalho inteira com SDK, caches e saídas de testes para a árvore Android.

```sh
bash scripts/sync.sh ../android-full full
mkdir ../android-full/vendor/reign
git archive HEAD | tar -x -C ../android-full/vendor/reign
```

Selecione apenas um dos fluxos a seguir. A máquina de build precisa ter ANDROID_HOME com Build Tools 35.0.0 para a conferência dos APKs. O verificador grava relatórios em .repo/reign-check.* e para ao detectar uma falha. Ele confere os HEADs, sem garantir a ausência de alterações locais. Revise repo status antes de compilar.

### Cuttlefish x86_64

```sh
python3 scripts/integrate.py ../android-full --virtual-only --apply
bash ../android-full/vendor/reign/scripts/build-product.sh virtual
```

### Moto G34 5G

Na árvore separada de fogos, gere vendor/motorola com o extract-files.py da revisão fixada e uma origem local autorizada. O diretório de entrada e o procedimento dependem do material disponível. Não use o modo ADB em aparelho pessoal. Os 27 arquivos de Wi-Fi Display fixados vêm da seção marvel_g A171WEH.20 das listas upstream. Os demais apontam para fogos_g V1UGS35H.75-14-3-12. A validação dos arquivos após os ajustes exige as versões corretas, inclusive WfdCommon.jar e WfdService.apk. O inventário confere presença e hashes fixados, sem certificar licenças, autenticidade de todos os arquivos ou compatibilidade de rádio.

Use um host de assinatura confiável. Em vendor/reign-local/avb.mk na raiz Android configure somente AVB_CUSTOM_KEY_PATH com o caminho absoluto canônico da chave RSA4096 dedicada e externa. Este fluxo prevê a mesma chave para vbmeta e vbmeta_system. A variável REIGN_AVB_SHA256 deve conter os 64 dígitos hexadecimais minúsculos do SHA-256 da chave pública no formato AVB, conferido por fonte independente. Não grave dados privados no Git nem use chaves de teste. Essa configuração cobre AVB. A assinatura de distribuição de APKs, APEX, payload e OTA é um trabalho separado.

```sh
python3 scripts/fogos_vendor.py ../android-full/device/motorola --vendor ../android-full/vendor/motorola
python3 scripts/integrate.py ../android-full --apply
bash ../android-full/vendor/reign/scripts/build-product.sh fogos
```

O comando executa o build dos módulos, do produto e de target-files-package. A saída de engenharia exige validação adicional de assinatura, SELinux, módulos, snapshots, drivers, boot e recuperação. Nenhum comando aqui grava o telefone. O passo de build integral ainda não foi executado com sucesso nesta entrega.

## Aplicativos pré-compilados opcionais

Após verificar a OTA e antes do build, em ambiente autorizado, execute na raiz do ReignOS com ANDROID_HOME configurado.

```sh
out/otaenv/bin/python scripts/lineage_apps.py ../android-full/vendor/reign-local/apps --from-image out/ota/product.img
python3 scripts/lineage_apps.py ../android-full/vendor/reign-local/apps
```

O importador local confere tamanho e SHA-256 da partição, nome, assinatura, SHA-256 e alinhamento de cada APK. Cria módulos android_app_import para a Calculadora e o Relógio no destino novo. O produto usa esses módulos apenas se o arquivo de configuração gerado existir. O script de build compara a saída com os mesmos hashes. Sem importação, permanece a compilação normal dos aplicativos da base. Não há APK de terceiros no ZIP.

## Limite dos testes

O AVD de aplicativos, o Cuttlefish e o fogos são três alvos distintos. O emulador do Android SDK não reproduz a pilha Motorola. [Evidências](TEST_RESULTS.md) e [pendências](../TASKS.md) identificam quais testes foram executados.
