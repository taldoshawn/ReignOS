# RETOMAR DAQUI

## Prévia 2 · 0.3.0-dev · 20/12/2026

Revisão técnica [aa076c2](https://github.com/taldoshawn/ReignOS/commit/aa076c2a5a22485bc6653e8882be5e40376768f3) do [PR 2](https://github.com/taldoshawn/ReignOS/pull/2). Componentes [50657150199](https://github.com/taldoshawn/ReignOS/actions/runs/50657150199) e AVD 35 [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949) aprovados. A verificação das fontes [50655413219](https://github.com/taldoshawn/ReignOS/actions/runs/50655413219) passou em [2cdc401](https://github.com/taldoshawn/ReignOS/commit/2cdc40102a602cae4ce4f1c5a71627146c6e8a91), com os mesmos patches e referências.

- O código próprio, os manifestos e os patches estão no repositório. Consulte [o guia](docs/PREVIEW-2.md), [as oito medições](docs/BENCHMARKS.md) e [os resultados](docs/TEST_RESULTS.md). Na tela inicial Reign, as medianas foram 2,803 GB disponíveis, 1,200 GB livres e 1,308 GB indisponíveis. A meta de 1 GB não foi atingida.
- Ao retomar, execute `python3 scripts/resume.py`, confira main e as execuções da integração. Para reproduzir a bancada, selecione API 35 em virtual.yml, sem controle nem canary. A API 37 ainda falha no controle gráfico.
- A próxima validação independente é testar as regras locais de Reign Root no AVD com bloqueio de tela temporário. Cobrir cancelamento, autenticação, reinício e restauração da recusa padrão. Conferir também navegação pelo toque, fontes ampliadas e rotação da Central. Não usar PIN ou dados reais.
- Para o sistema integrado, execute `python3 scripts/preflight.py --require-aosp` e compile Cuttlefish em um host compatível. Valide a entrada em Opções do desenvolvedor antes de tratar a integração como pronta. Para o fogos, continuam pendentes a origem do vendor e do firmware, os dois hashes de Wi-Fi Display, assinatura própria, boot e recuperação. Nenhuma instalação autorizada no telefone nem release.

## Histórico da Prévia 1

- Prévia 1 para revisão, originada em 61afede. GitHub Actions em [df86a25](https://github.com/taldoshawn/ReignOS/commit/df86a25cea15249e2f5dfa35dbdcbe38ce101c82). Componentes [50651751192](https://github.com/taldoshawn/ReignOS/actions/runs/50651751192) e Android 15 com KVM [50651649855](https://github.com/taldoshawn/ReignOS/actions/runs/50651649855). Na etapa anterior, 8fb7de7, foram conferidos componentes [50651148610](https://github.com/taldoshawn/ReignOS/actions/runs/50651148610), fontes [50651220569](https://github.com/taldoshawn/ReignOS/actions/runs/50651220569) e OTA [50651225578](https://github.com/taldoshawn/ReignOS/actions/runs/50651225578). Consulte o [guia](docs/PREVIEW-1.md) e os [resultados](docs/TEST_RESULTS.md).
- Foram conferidos os 134 arquivos da revisão técnica no GitHub e na cópia de desenvolvimento. Últimos testes locais com 50 testes Python e 26 verificações Java. O [kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) e o [controle API 37 reprovado](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) são da base anterior. Nenhuma release foi publicada.
- Tarefa 2 bloqueada. Em 20/12 só foram identificadas as imagens AOSP x86_64 37.2 r8 e 37.0 r6 já testadas. Quando houver revisão nova, fixar os dados e testar controle antes do fluxo com apps. Manter a verificação de foco e de estabilidade.
- Tarefa 4 com busca, HOME e retorno ao Launcher3 confirmados na API 35 com KVM. Continuar com regressão de acessibilidade e teste de jogos em AVD limpo. O ensaio anterior sem aceleração teve ANRs.
- Para 3 e 5, verificar capacidade com `python3 scripts/preflight.py --require-aosp` e validar Soong em Cuttlefish. Para 6 e 7 faltam fontes autorizadas do fornecedor, revisão de dois hashes do Wi-Fi Display e assinatura própria. As imagens de referência falham na política local de AVB. Não instalar.
- Ao retomar num clone, usar `python3 scripts/resume.py`, conferir origin/main e Actions com acesso próprio e comparar alterações locais antes de integrar. Comandos de validação e build em BUILD.md.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
