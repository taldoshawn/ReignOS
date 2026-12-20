# Como reproduzir

No celular, use a aba [Actions](https://github.com/taldoshawn/ReignOS/actions) do repositório no GitHub. Escolha **Componentes** e **Run workflow**, na branch main. Para abrir e testar os apps, use **Testar APKs e Core no emulador** e escolha API 37 ou 35. O celular serve apenas para acompanhar os logs. Não instale os artefatos no telefone principal. Os limites gratuitos estão em [CI](CI.md).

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

Os APKs experimentais ficam em out/apps. A chave V3 é efêmera. Em outro build, use um AVD novo. A CLI e o NDK r29 estão em [CORE](CORE.md). O kernel tem [guia próprio](KERNEL.md). Os scripts de build não instalam nada nem se conectam ao telefone.

## Método A · inspecionar a base oficial

Em Linux x86_64 com CPython 3.12 e glibc recente, reserve ao menos 2 GB de disco e memória para o verificador oficial que lê o pacote inteiro. O verificador e o esquema de payload são baixados por SHA de commit e conferidos por SHA-256.

```sh
python3.12 -m venv out/otaenv
out/otaenv/bin/pip install --require-hashes --only-binary=:all: -r reign/updater/requirements.txt
out/otaenv/bin/python scripts/ota.py --extract
python3 scripts/audit.py --vbmeta out/ota/vbmeta.img
```

O último comando deve retornar 1 para esta referência devido a flags 3. Sem --extract, nenhuma imagem é reconstruída. A opção --zip CAMINHO usa a cópia exata fixada no catálogo. Se o espelho retirar a nightly, o procedimento exige cópia confiável da mesma revisão ou atualização revisada do lock. Um .part inválido deve ser descartado. A ferramenta não gera OTA. Veja [OTA](OTA.md).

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

Para fogos, use uma árvore integral separada. Antes do build, providencie os blobs autorizados usando device/motorola/fogos/extract-files.py conforme a revisão do [extrator](SOURCES.md), fora do Git principal. Aplique scripts/integrate.py com --apply sem --virtual-only. O BoardConfig requer WITH_AVB e AVB_CUSTOM_KEY_PATH dedicado a RSA4096. Não coloque chaves na árvore. As variáveis precisam ser disponibilizadas ao Make pela configuração segura do ambiente de assinatura. A proteção contra o nome testkey é uma verificação preliminar. A chave real e a cadeia precisam de verificação independente. Se qualquer pré-requisito faltar, não empacote. O alvo para compilação de engenharia é `breakfast fogos userdebug`. Não publique o resultado como OTA.

O script de integração faz pré-checagem dos patches antes de escrever. A opção --undo --apply com os mesmos alvos reverte as alterações se ainda forem compatíveis. Em caso de interrupção entre árvores, inspecione git diff em cada repositório antes de qualquer nova tentativa. Não descarte edições alheias. Builds incrementais pressupõem a mesma revisão, alvo, configuração e chaves. Use saídas distintas para produtos diferentes.
