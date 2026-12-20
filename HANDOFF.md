# RETOMAR DAQUI

- Último marco concluído — inventário de vendor e comparação dos firmwares de toque no ramdisk de boot. Último commit técnico de referência [1420cd5](https://github.com/taldoshawn/ReignOS/commit/1420cd5). Ver [relatório](docs/vendor-inventory-20261219.json) e [ABI do kernel](docs/abi-50635442436/abi.json).
- Builds em andamento — nenhuma na conferência de troca de conta. [CI 50640216312](https://github.com/taldoshawn/ReignOS/actions/runs/50640216312), [API 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042) e [kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) passaram. 30 testes Python locais aprovados. [Controle API 37 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) reprovado mesmo sem ReignOS.
- Tarefa atual — 2. Etapa de seleção de uma imagem corrigida para o AVD Android 17. A última consulta encontrou apenas AOSP x86_64 37.2 r8 e 37.0 r6, ambas já testadas. Ver KNOWN_ISSUES.md, docs/CI.md, .github/scripts/virtual.sh e .github/workflows/virtual.yml.
- Comandos iniciais — `python3 scripts/resume.py`, `git fetch origin`, `git log -10 --oneline origin/main`, `gh run list --limit 15`, `python3 -m unittest discover -s tests` e `python3 scripts/audit.py`. Seguir AGENTS.md com acesso próprio. Recuperação de artefatos e recompilação em BUILD.md.
- Próxima ação — verificar se mudou o catálogo do SDK. Com revisão nova, fixar a versão e executar `gh workflow run virtual.yml -f api=37 -f control=true`. Exigir controle estável e depois fluxo completo com foco, busca, Core, PID estável e sem aborto. Evitar repetir a matriz anterior.
- Se o bloqueio persistir, retomar a tarefa 4 pelo teste de retorno à HOME original na API 35 após usar o ReignLauncher. Registrar a HOME inicial, restaurá-la e verificar foco e estabilidade no AVD descartável. O perfil virtual inspirado no G34 foi apenas discutido. Não existe emulação fiel dos drivers do fogos.
- Demais bloqueios — tarefas 3 a 5 dependem de capacidade gratuita para Soong integral. Conferir `python3 scripts/preflight.py --require-aosp` no novo ambiente. Na tarefa 6 ainda faltam origem e licenças dos blobs. Sem ROM instalável, assinatura própria ou validação física do XT2363-1 RETBR.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
