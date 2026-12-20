# Compilação modular e validação na nuvem

No fluxo manual de emulador da Prévia 2, selecione a API 35 com os dois controles opcionais desligados. O AVD usa 4096 MiB e coleta três amostras por tela. Confira os arquivos de `memory/` e as oito capturas descritas no [guia](PREVIEW-2.md). O teste 37 é separado e continua bloqueado pela imagem de referência. A suíte Java inclui as regras negativas de Reign Root.

Em **Actions**, selecione o fluxo e **Run workflow** sobre a revisão a testar. O GitHub precisa reconhecer o fluxo na branch padrão. Refaça apenas o job que falhou usando **Re-run failed jobs**. Confira o SHA no topo da execução antes de comparar artefatos. O mesmo SHA pode gerar APKs com assinaturas temporárias diferentes.

| Fluxo | Disparo | O que verifica |
|---|---|---|
| [Componentes](../.github/workflows/ci.yml) | push em main, pull request ou manual | Diagnóstico do runner, actionlint, ShellCheck, auditoria, fontes locais, unittest, Rust host e Android ARM64, testes Java do Launcher, APKs de teste |
| [Conferir fontes](../.github/workflows/upstream-check.yml) | manual | Configuração do kernel e alterações nas referências externas fixadas. Investigar divergências antes de atualizar os pins. |
| [Configuração do kernel](../.github/workflows/kernel-config.yml) | manual | Checkout raso da revisão do SM6375 e geração de configuração ARM64, objetos e opção de Image e módulos. A produção de boot.img e os testes físicos continuam separados. |
| [Emulador](../.github/workflows/virtual.yml) | manual | KVM, AVD Android 35 ou 37.2 x86_64, abertura, foco, PID, PNG e PSS/RSS por aplicativo, execução de reignctl Android x86_64 e leitura do JSON |

**Artefatos experimentais** ficam na execução por até cinco dias para APKs e CLI e três para PNGs. No diretório descompactado dos binários, execute `sha256sum -c SHA256SUMS`. A extração pode perder o bit executável. O hash detecta corrupção, sem autenticar a origem por si só. Confira o repositório, o evento e o commit que executou o workflow. Não distribua binários de PRs como versões confiáveis. A chave de teste não acompanha os APKs. Não há publicação de releases, assinatura de produção ou acesso a dispositivo físico.

**Isolamento**. Os fluxos usam apenas permissões de leitura de conteúdo, checkout sem credenciais persistidas e ações externas fixadas por SHA. O job virtual requer runner hospedado e confirma serial, propriedade QEMU e nome exclusivo do AVD antes da instalação. Os logs do emulador podem conter a pilha de uma falha em aparelho virtual descartável. Cada inicialização é limpa. O teste é de componentes em Android genérico, sem validação do kernel Motorola, da ROM integrada, de um firmware físico ou de desempenho em ARM.

**Reprodutibilidade**. A CI usa Ubuntu 24.04 x64, JDK 17, plataforma 35, Build Tools 35.0.0, Rust 1.89.0 e NDK 29.0.14206865. O SDK Manager usa [metadados oficiais da imagem AVD](https://dl.google.com/android/repository/sys-img/android/sys-img2-3.xml) e o teste exige a revisão 2 para API 35 e 8 para 37.2. A imagem do runner, as revisões de ferramentas Linux e do executável do emulador podem mudar. Veja **Set up job** e as versões nos logs. Consulte o [inventário de software](https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md). As dependências Rust são compiladas offline após instalar a toolchain. Não são armazenados caches compartilhados, chaves ou cópias de ROMs.

## Orçamento e limites

- O [runner hospedado padrão para repositório público](https://docs.github.com/en/actions/reference/runners/github-hosted-runners) em Ubuntu 24.04 x64 tem 4 vCPUs, 16 GB de RAM e 14 GB de SSD documentados. O espaço efetivo varia. Confira `python3 scripts/preflight.py` no log. A saída considera a afinidade e os limites visíveis na raiz do cgroup v2.
- O [limite por job](https://docs.github.com/en/actions/reference/limits) é de 6 horas. Aqui os tempos máximos são 10 a 90 minutos. A execução mais nova cancela a anterior no mesmo grupo. Há apenas jobs ligados ao próprio projeto e nenhum cron. [Uso excessivo pode sofrer restrições](https://docs.github.com/en/site-policy/github-terms/github-terms-for-additional-products-and-features).
- [O processamento é gratuito em repositórios públicos com runners padrão](https://docs.github.com/en/billing/concepts/product-billing/github-actions). A tabela do plano Free informa 500 MB para artefatos, compartilhados com Packages, e 10 GB de cache por repositório. Trate os 500 MB como teto conservador. Os fluxos não ativam cotas pagas. A disponibilidade real depende da conta.
- O [AOSP](https://source.android.com/docs/setup/start/requirements) exige ao menos 400 GB de disco livre e 64 GB de RAM. `python3 scripts/preflight.py --require-aosp` encerra com erro se faltar capacidade ou x86_64. É uma triagem. O dispositivo, a configuração de compilação e os arquivos temporários podem demandar mais. Um runner padrão não sustenta a árvore completa. Jobs independentes não compartilham dependências intermediárias de Soong e Ninja. A compilação integral requer ambiente maior e as fontes e licenças corretas.

No workflow virtual, control=true pula a compilação e instalação de componentes e testa Configurações → HOME. canary=true compara o host 37.4.4 em API 37. Confira a versão no log. No workflow do kernel com image=true, a partir de ce6d55f o upload precede a validação da ABI para permitir diagnóstico de falhas. A presença de artefato não implica aprovação.

## Prévia local no emulador

O comando `bash scripts/preview-lab.sh` foi preparado para um AVD novo e descartável chamado reignlab, AOSP API 35 r2 x86_64 na porta 5554, já iniciado com Launcher3 como HOME. A verificação recusa aparelho USB, outra imagem ou nome de AVD divergente. Compile os APKs e o Core x86_64 conforme BUILD.md. O ensaio usa instalação normal, solicita pt-BR ao Launcher, troca a HOME do AVD, captura as telas e confere o retorno ao Launcher3. A execução do fluxo local completo exige um AVD vazio. O fluxo em Actions continua com guarda independente.

No laboratório de software foram usados o emulador Linux 37.3.10 (16970787), imagem x86_64-35_r02, CPU em TCG, SwiftShader, 720 × 1600 e 280 dpi. Emulação por software prolonga a primeira inicialização e pode causar timeouts. Essa resolução não reproduz GPU, processador, rádio, bateria ou memória do telefone.

O segundo perfil permitido é reignfast na porta 5556. Neste caso, passe reignfast como único argumento do script. Com REIGN_LINEAGE_APPS apontando para o diretório criado pelo importador, o ensaio verifica os dois APKs locais e instala somente pacotes ausentes. Não remove nem substitui o relógio nativo do AVD. Um evento de ANR, falha de processo ou troca do PID invalida a certificação de estabilidade, mesmo se as capturas estiverem corretas.

A rodada de aplicativos da API 35 em Actions pede português do Brasil, confere o texto do botão Jogos, troca a HOME, verifica a busca por pacote e restaura o Launcher3. O fluxo de componentes rejeita também eventos de ANR e de queda no buffer de eventos. A verificação da HOME restaurada exige a árvore de interface do launcher original e uma nova confirmação do foco. O Monitor também usa pt-BR na API 35. Consulte [as execuções](TEST_RESULTS.md).
