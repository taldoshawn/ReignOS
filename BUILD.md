# Como reproduzir

Para a **Prévia 2 (0.3.0-dev)**, leia [o guia](docs/PREVIEW-2.md). O teste de interface usa a opção 35. A compilação de aplicativos exige os dois módulos na árvore para a suíte Java. A sincronização mínima também inclui Settings. O [gerador de abertura](docs/ABERTURA.md) usa o JDK do host. O script de produto seleciona a coroa ReignOS por padrão em virtual e fogos. Para preservar a abertura original da LineageOS, defina `REIGN_BOOT_ANIMATION=0` antes do comando de build.

No celular, use a aba [Actions](https://github.com/taldoshawn/ReignOS/actions) do repositório no GitHub. Escolha **Componentes** e **Run workflow**, na branch main. Para abrir e testar os apps, use **Testar APKs e Core no emulador** e escolha API 37 ou 35. O celular serve apenas para acompanhar os logs. Não instale os artefatos no telefone principal. Os limites gratuitos estão em [CI](docs/CI.md).

## Host e componentes

Use Linux x86_64, Bash, Git, Git LFS, curl, tar, zip, unzip, OpenSSL, Python 3.12, binutils e compilador C. Verifique as [licenças do SDK Android](https://developer.android.com/studio/terms) e do [Corretto](https://github.com/corretto/corretto-17) antes de baixar. Se houver JDK 17, plataforma 35 e Build Tools 35.0.0, configure ANDROID_HOME e PATH e pule setup-android. A instalação local usa hashes fixados e fica em .sdk, fora do Git.

```sh
python3 scripts/preflight.py
python3 scripts/audit.py
python3 -m unittest discover -s tests -v
bash scripts/setup-android.sh
export ANDROID_HOME="$PWD/.sdk" JAVA_HOME="$PWD/.sdk/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
bash packages/apps/ReignLauncher/tests/run.sh
bash scripts/build-apps.sh
```

Os APKs experimentais ficam em out/apps. A chave V3 é efêmera. Em outro build, use um AVD novo. A CLI e o NDK r29 estão em [CORE](docs/CORE.md). O kernel tem [guia próprio](docs/KERNEL.md). Os scripts de build não instalam nada nem se conectam ao telefone.

## Método A · inspecionar a base oficial

Em Linux x86_64 com CPython 3.12 e glibc recente, reserve ao menos 2 GB de disco e memória para o verificador oficial que lê o pacote inteiro. O verificador e o esquema de payload são baixados por SHA de commit e conferidos por SHA-256.

```sh
python3.12 -m venv out/otaenv
out/otaenv/bin/pip install --require-hashes --only-binary=:all: -r reign/updater/requirements.txt
out/otaenv/bin/python scripts/ota.py --extract
python3 scripts/audit.py --vbmeta out/ota/vbmeta.img
```

O último comando deve retornar 1 para esta referência devido a flags 3. Sem --extract, nenhuma imagem é reconstruída. A opção --zip CAMINHO usa a cópia exata fixada no catálogo. Se o espelho retirar a nightly, o procedimento exige cópia confiável da mesma revisão ou atualização revisada do lock. Um .part inválido deve ser descartado. A ferramenta não gera OTA. Veja [OTA](docs/OTA.md).

## Método B · árvore Android dedicada

Use outra pasta. A sincronização mínima testa dependências sem baixar o kernel ou a plataforma inteira. O launcher repo v2.75 é validado por SHA-256. Se o distribuidor trocar a versão, confira a procedência antes de mudar o hash. A verificação de capacidade do modo full segue a referência do AOSP. Não execute full nos runners padrão.

```sh
bash scripts/sync.sh ../android-check minimal
python3 scripts/integrate.py ../android-check
```

Em infraestrutura adequada, faça o sync completo em diretório dedicado, clone o ReignOS em vendor/reign e mantenha a mesma revisão da ferramenta que gerou a árvore. Execute a partir da raiz do ReignOS. O comando seguinte prepara **somente o alvo virtual**.

```sh
bash scripts/sync.sh ../android-full full
git clone --local "$PWD" ../android-full/vendor/reign
git -C ../android-full/vendor/reign checkout --detach "$(git rev-parse HEAD)"
python3 scripts/integrate.py ../android-full --virtual-only --apply
cd ../android-full
source build/envsetup.sh
breakfast cf_phone_x86_64 userdebug
m ReignLauncher ReignMonitor reignctl
m
```

O modo virtual usa o produto Cuttlefish da Lineage, sem módulos Motorola. O fluxo de AVD no GitHub roda em outra imagem Android genérica. Ambos têm objetivos diferentes. A compilação integral via Soong/Ninja e o boot do produto Cuttlefish permanecem sem teste.

Para fogos, use uma árvore integral separada. Antes do build, providencie os blobs autorizados usando device/motorola/fogos/extract-files.py conforme a revisão do [extrator](docs/SOURCES.md), fora do Git principal. Aplique scripts/integrate.py com --apply sem --virtual-only. O BoardConfig requer WITH_AVB e AVB_CUSTOM_KEY_PATH dedicado a RSA4096. Não coloque chaves na árvore. As variáveis precisam ser disponibilizadas ao Make pela configuração segura do ambiente de assinatura. A proteção contra o nome testkey é uma verificação preliminar. A chave real e a cadeia precisam de verificação independente. Se qualquer pré-requisito faltar, não empacote. O alvo para compilação de engenharia é `breakfast fogos userdebug`. Não publique o resultado como OTA.

O script de integração faz pré-checagem dos patches antes de escrever. A opção --undo --apply com os mesmos alvos reverte as alterações se ainda forem compatíveis. Em caso de interrupção entre árvores, inspecione git diff em cada repositório antes de qualquer nova tentativa. Não descarte edições alheias. Builds incrementais pressupõem a mesma revisão, alvo, configuração e chaves. Use saídas distintas para produtos diferentes.

## Retomada em outra conta

Em máquina Linux autorizada use git clone https://github.com/taldoshawn/ReignOS.git e entre em ReignOS. Confira gh auth status e gh repo view --json viewerPermission sem copiar chaves. Cada sessão usa sua própria conexão. Escolha um ID em HANDOFF ou docs/TEST_RESULTS.md.

```sh
gh run list --limit 15
gh run view "$ID" --json headSha,status,conclusion,url
gh run view "$ID" --log-failed
gh run download "$ID" --dir "out/runs/$ID"
```

Use um diretório novo. Confira SHA256SUMS no diretório de cada componente. Se expirado, compare o SHA com main. Para repetir exatamente o código antigo use um checkout separado do SHA e as instruções dessa revisão. Para testar main atual use gh workflow run ci.yml --ref main, gh workflow run kernel-config.yml --ref main -f image=true ou gh workflow run virtual.yml --ref main -f api=37. Registre o novo ID e acompanhe com gh run watch ID. Nunca dispare por cima de uma execução ativa do mesmo grupo.

## ABI de módulos de uma compilação

Execute o sync mínimo e baixe o artefato kernel-lab da execução com image=true em um diretório novo. Requer Python 3.12. Para um ZIP descompactado em out/kernel use

```sh
python3 scripts/module_abi.py out/kernel ../android-check/device/motorola/fogos > out/abi.json
```

A saída 0 indica coerência estática nas verificações implementadas, 1 indica divergências e 2 indica falha estrutural. modinfo, nm e modprobe --show-modversions inspecionam os .ko no runner sem carregá-los. O relatório usa as listas fixadas, header ELF, vermagic, CRCs, fornecedores de símbolos, grafo de dependências fortes e conjunto de recovery. A ordem calculada não substitui modules.load. Os hashes dos .ko identificam os objetos observados no build. Não provam compatibilidade com vendor externo, assinaturas ou execução no telefone. Não misture dados de duas execuções.

Execute `python3 scripts/check_products.py` com rede e Git para baixar somente as duas árvores necessárias em uma pasta temporária e validar os patches e a reversão. O teste verifica nomes dos módulos Soong, inclusão no produto, ausência do canal de atualização antigo e escopo do fragmento e do AVB. A configuração restrita ao virtual não altera o BoardConfig físico. O teste não executa Soong. O workflow upstream-check.yml também faz esta verificação.

## Recovery oficial versus kernel de laboratório

Depois do sync mínimo, da extração verificada da OTA e da recuperação do kernel-lab em out/ker, use o ambiente Python isolado da seção de OTA.

```sh
out/otaenv/bin/pip install --only-binary=:all: lz4==4.4.4 pyelftools==0.32
out/otaenv/bin/python scripts/recovery_abi.py out/ker ../android-check/device/motorola/fogos out/ota/vendor_boot.img
```

O leitor limita-se à imagem com hash fixado e ao formato observado. Decodifica LZ4 legado e newc em memória sem extrair caminhos, montar volumes ou executar módulos. Compara as versões de símbolos solicitadas pela referência com os exports da compilação selecionada. Não use o resultado para misturar binários ou autorizar instalação.

O comando python3 scripts/resume.py exige Git, Python e gh autenticado na nova conta. Consulta a main, as 20 execuções mais recentes, o último resultado dos workflows fora dessa janela e até 100 execuções por estado em andamento e na fila, aponta jobs ativos e falhas sem registro e recusa árvore divergente ou suja. Não faz checkout, push, download de binários ou disparos automáticos. Confira também os IDs importantes fora dessa janela em HANDOFF.md.

Para o controle execute `gh workflow run virtual.yml -f api=37 -f control=true`. Depois da aprovação, execute o fluxo normal com control=false. A regressão Android 15 usa `gh workflow run virtual.yml -f api=35`.

Para inspecionar vendor separadamente use `out/otaenv/bin/python scripts/ota.py --vendor --zip CAMINHO_DO_ZIP`. Reserve mais 810 MB. O hash da partição vem do manifesto do payload autenticado, registrado em reign/updater/fogos.json. Mantenha a imagem local em out/ota. Não a publique nem a use como autorização de redistribuição de blobs.

Após reconstruir vendor e instalar as dependências da seção de recovery, use o leitor ext4 em espaço de usuário. Não requer root ou montagem.

```sh
out/otaenv/bin/pip install --only-binary=:all: dissect.extfs==3.15 dissect.cstruct==4.7 dissect.util==3.24
out/otaenv/bin/python scripts/vendor_abi.py out/ker ../android-check/device/motorola/fogos out/ota/vendor.img > out/vendor-abi.json
```

O teste exige a ordem de modules.load sem sufixos .ko no sistema de arquivos, a mesma blocklist ignorando espaços, os caminhos de modules.dep e o conjunto de dependências transitivas para cada módulo. Registra softdep separadamente. Não testa a sequência dinâmica de init.

## Conferência do produto montado em diretórios

Após a compilação de plataforma, mantenha ANDROID_HOME apontando para o SDK 35 e forneça a pasta ANDROID_PRODUCT_OUT gerada pelo build. Para fogos use `bash scripts/check-product-out.sh "$ANDROID_PRODUCT_OUT" aarch64-linux-android`. Para Cuttlefish use x86_64-linux-android. Os testes leem product/app/ReignLauncher, product/app/ReignMonitor e system/bin/reignctl e falham se um componente faltar. Uma mudança legítima de SDK, permissões ou partição exige revisar os critérios. apksigner verify confirma a assinatura do APK sem estabelecer confiança na chave de produção.

Para testar apenas o verificador antes de ter Soong, após compilar os dois APKs e a CLI, crie uma estrutura temporária fora do produto real.

```sh
fixture=$(mktemp -d)
for app in ReignLauncher ReignMonitor; do
  install -D -m644 "out/apps/$app.apk" "$fixture/product/app/$app/$app.apk"
done
target=aarch64-linux-android
install -D -m755 "reign/core/target/$target/release/reignctl" "$fixture/system/bin/reignctl"
bash scripts/check-product-out.sh "$fixture" "$target"
```

## Revisões da árvore integral

O modo full de sync.sh confere os HEADs locais depois da sincronização e registra apenas caminhos e commits em .repo/reign-heads-DATA-PID.json. Para repetir em checkout existente antes da integração, a partir de sua raiz use `python3 vendor/reign/scripts/sources.py verify .repo/reign.xml --tree "$PWD" --full-heads ../reign-heads.json`. Informe um nome novo. A verificação rejeita diretórios ausentes, repositórios pais e HEADs divergentes. Resolve tags AOSP a commits locais. Um erro de tag exige conferir a origem e o fetch do projeto afetado. O relatório não inclui alterações sem commit. Confira também repo status e os patches aplicados. Antes de sair da sessão, preserve o JSON revisado no Git do projeto e registre no HANDOFF a revisão do ReignOS usada no produto. Até existir sync integral aprovado, o manifesto e seus pins continuam sendo a referência reproduzível.

## Inventário de referência de firmware

Após os dois modos de extração, --extract e --vendor, com os pacotes Python indicados acima, execute `out/otaenv/bin/python scripts/vendor_inventory.py ../android-check/device/motorola out/ota/vendor.img`. O comando espera boot.img na mesma pasta e as listas originais no sync mínimo. Compara as cópias de toque no ramdisk de boot com o vendor e consulta os tamanhos em docs/ota-20261219.json. As 17 partições de firmware são conferidas pelo nome nesse relatório, sem extrair ou instalar seu conteúdo.

## Prévia 1

O [guia do pacote](docs/PREVIEW-1.md) acrescenta o fluxo do ZIP, a importação local de dois APKs pré-compilados, a auditoria das nove imagens AVB e o comando de compilação integrada. Os comandos completos de fogos dependem de vendor autorizado e assinatura dedicada.
