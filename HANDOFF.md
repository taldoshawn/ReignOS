# RETOMAR DAQUI

- Última série de desenvolvimento local a partir de 61afede, revisão técnica a3e7c9e. Os identificadores locais podem mudar ao aplicar os patches com git am. O ZIP de fontes preserva o conteúdo sem histórico. Veja [Prévia 1](docs/PREVIEW-1.md) e [resultados locais](docs/TEST_RESULTS.md).
- Sem publicação, push ou CI nova. GitHub consultado em modo de leitura. Últimas evidências públicas da base anterior — [CI 50640216312](https://github.com/taldoshawn/ReignOS/actions/runs/50640216312), [API 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042), [kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) e [controle API 37 reprovado](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652).
- Tarefa 2 bloqueada. Em 20/12 só foram identificadas as imagens AOSP x86_64 37.2 r8 e 37.0 r6 já testadas. Quando houver revisão nova, fixar os dados e testar controle antes do fluxo com apps. Manter a verificação de foco e de estabilidade.
- Tarefa 4 em andamento. Repetir o fluxo atualizado da API 35 em AVD novo com KVM. O ensaio local sem aceleração teve ANRs. Não usar as capturas como aprovação do produto.
- Para 3 e 5, verificar capacidade com `python3 scripts/preflight.py --require-aosp` e validar Soong em Cuttlefish. Para 6 e 7 faltam fontes autorizadas do fornecedor, revisão de dois hashes do Wi-Fi Display e assinatura própria. As imagens de referência falham na política local de AVB. Não instalar.
- Ao retomar num clone, usar `python3 scripts/resume.py`, conferir origin/main e Actions com acesso próprio e comparar alterações locais antes de integrar. Comandos de validação e build em BUILD.md.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
