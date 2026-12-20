# Auditoria defensiva do ReignOS

Antes de publicar, execute na raiz do repositório em Linux com Python 3 e Git.

```sh
python3 -m unittest discover -s tests -p test_audit.py -v
python3 scripts/audit.py
git diff --cached --stat
python3 scripts/audit.py --index
```

O primeiro modo lê arquivos rastreados e os ainda sem versão que o Git não ignora. O segundo lê os blobs preparados com `git add`, inclusive se o arquivo em disco já mudou. Depois de cada mudança no índice, repita a última verificação e revise o diff localmente. Saída 0 indica que o conjunto não vazio passou pelas regras automáticas, 1 indica alertas ou conjunto vazio e 2 indica leitura incompleta. O relatório informa caminho e motivo, sem reproduzir os valores detectados.

## Regras e limites

- **Fontes** — bloqueia links, submódulos e arquivos maiores que 4 MiB na árvore própria para revisão. Detecta extensões sensíveis, incluindo PK8, imagens, APK e keystores, e alguns formatos binários pelos primeiros bytes. Produtos devem ficar em `out/` ignorado. Guarde chaves de distribuição em ambiente separado.
- **Segredos** — procura marcadores de chaves privadas PEM, padrões comuns de tokens do GitHub, identificadores de credenciais AWS e senhas em URLs HTTP. Segredos arbitrários, formatos codificados, arquivos ignorados e histórico Git ficam fora da cobertura. Revogue credenciais expostas imediatamente, mesmo após remover o arquivo.
- **Apps** — verifica XML de origem, flags de depuração, tráfego em texto claro, UID compartilhado, filtros sem exportação explícita e serviços, receptores ou provedores exportados sem permissão explícita. Revise também o manifesto final do APK, as permissões realmente concedidas e as entradas recebidas pelas atividades públicas. Exigir uma permissão no XML não garante a força dessa permissão.
- **Actions** — identifica usos textuais comuns de ações externas sem SHA completo e sinaliza `pull_request_target` e `write-all`. A regra é uma heurística de texto, sujeita a omissões e falsos positivos, inclusive em comentários e blocos YAML. Confirme origem, conteúdo da revisão, dependências transitivas, escopos, eventos e comandos de shell. O SHA impede que uma tag mutável selecione outra revisão. A confiança na revisão depende de análise separada.

## Revisão antes de distribuir

1. Verifique procedência e licença de cada entrada, inclusive blobs. Revise artefatos do CI antes de reutilizá-los. Hashes no mesmo artefato ajudam a detectar danos, mas por si só não comprovam autoria.
2. Mantenha testes de contribuição sem segredos e com token de leitura. Nunca assine código de pull requests com uma chave de distribuição. Uma assinatura de teste efêmera não oferece continuidade para atualização.
3. Exija validação independente de assinatura OTA, AVB, compatibilidade de destino, índices de rollback e recuperação. Não trate a inspeção de metadados ou uma compilação como autorização de instalação.
4. Confirme SELinux Enforcing, criptografia e ausência de acesso administrativo por padrão em um aparelho de laboratório. Resultados do host ou emulador não atestam essas propriedades no fogos.

## Inspeção estática do vbmeta principal do fogos

O modo abaixo lê apenas um arquivo regular local. Não acessa o telefone. Use `--avb-key-sha256` com o SHA-256 dos bytes de uma chave pública AVB de procedência independente, se disponível. Não use o hash que a própria imagem acabou de informar como âncora de confiança.

```sh
python3 scripts/audit.py --vbmeta /caminho/vbmeta.img --min-rollback 36
```

A ferramenta verifica tamanhos, limites, alinhamento dos blocos, algoritmo RSA suportado, digest do cabeçalho e bloco auxiliar, flags e índice de rollback na posição principal 0. O piso 36 vem de [BoardConfig.mk do fogos](https://github.com/LineageOS/android_device_motorola_fogos/blob/fcd0be731f83e5fb80e42be061d47b0d78f627ae/BoardConfig.mk). Em novas versões, atualize o piso conforme a árvore revisada e o estado de rollback do laboratório. A saída 1 sinaliza divergência de política ou digest e 2 sinaliza erro estrutural ou de leitura. Saída 0 cobre somente essas verificações. A assinatura, os descritores, as partições encadeadas, a identidade do aparelho e o estado do bootloader permanecem sem validação. O JSON registra `signature_verified: false` inclusive quando o digest e o hash da chave coincidem.

### Resultado independente obtido na sessão

- [Imagem oficial do fogos de 19/12/2026](https://mirrorbits.lineageos.org/full/fogos/20261219/vbmeta.img) com 8.192 bytes. SHA-256 `21d403826db68bcd1a6aa45f453b1d3e5ff66123ac172176cf0cb79a67de0f62` igual ao catálogo de downloads. O digest interno também confere.
- **Reprovada pela política do ReignOS** com saída 1. Tanto o auditor quanto `avbtool info_image` do AOSP leram SHA256_RSA4096, rollback 36, posição 0 e flags 3. Os dois bits instruem o AVB a desativar a verificação de hashtree e a verificação da imagem. O arquivo não determina o comportamento em execução do XT2363-1 do usuário. A assinatura do ZIP OTA é uma verificação distinta.
- O [BoardConfigCommon.mk](https://github.com/LineageOS/android_device_motorola_sm6375-common/blob/ea3f75db6a3e037ed4286c0890ffb433072e0540/BoardConfigCommon.mk#L148-L166) adiciona essas flags se `WITH_AVB` não for `true`. Antes de uma imagem física, exigir AVB ativo, chaves próprias protegidas, verificação da cadeia completa, testes de rollback e recuperação. Não corrigir a imagem upstream editando bytes do cabeçalho.
- Como controle positivo, uma imagem de teste assinada localmente pelo `avbtool make_vbmeta_image` com chave efêmera RSA2048, flags 0 e índice 36 passou no auditor e em `avbtool verify_image` com a chave do teste. O controle testa uma estrutura isolada, sem validar drivers ou um sistema operacional.

Referências AOSP para Android 17 r1 — [cabeçalho AVB](https://android.googlesource.com/platform/external/avb/+/refs/tags/android-17.0.0_r1/libavb/avb_vbmeta_image.h), [algoritmos](https://android.googlesource.com/platform/external/avb/+/refs/tags/android-17.0.0_r1/libavb/avb_crypto.h) e [avbtool](https://android.googlesource.com/platform/external/avb/+/refs/tags/android-17.0.0_r1/avbtool.py).
