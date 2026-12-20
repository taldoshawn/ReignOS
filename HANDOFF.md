# RETOMAR DAQUI

- Em ff35f07 a [CI 50638476737](https://github.com/taldoshawn/ReignOS/actions/runs/50638476737) passou. Acompanhar [controle API 37 sem ReignOS 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) e [fluxo API 35 50638482194](https://github.com/taldoshawn/ReignOS/actions/runs/50638482194). Host 37.4.4 reproduziu o aborto em 50638083878. Ver KNOWN_ISSUES.md.
Em fea3ae7 foi enviado o coletor. Iniciadas [compilação do kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) e [CI 50635441122](https://github.com/taldoshawn/ReignOS/actions/runs/50635441122). Conferir gh run view 50635442436 antes de repetir. Recuperar module-evidence.json e Module.symvers do mesmo artefato.
- Último marco concluído — continuidade na raiz e inventário de 60 módulos. Último commit técnico de referência ff35f07. Base documental 3666a03.
- Tarefa atual — 1. A etapa pendente é capturar metadados dos .ko reais no runner antes de seu descarte. Arquivos kernel/build.sh, scripts/kernel_report.py, .github/workflows/kernel-config.yml e tests/test_kernel.py.
- Comandos — git fetch origin, git log -10 --oneline origin/main, gh run list --limit 15, python3 -m unittest discover -s tests, python3 scripts/audit.py.
- Passaram [componentes 50634436953](https://github.com/taldoshawn/ReignOS/actions/runs/50634436953) e [kernel 50579333896](https://github.com/taldoshawn/ReignOS/actions/runs/50579333896). Falhou [AVD 50634437951](https://github.com/taldoshawn/ReignOS/actions/runs/50634437951). Verificar execuções no início desta seção.
- Bloqueios — o artefato antigo não contém os .ko. Falha gráfica do AVD 37, falta de infraestrutura integral, vendor e testes físicos.
- Próxima ação — baixar artefato após conclusão e executar scripts/module_abi.py conforme BUILD.md. Concluir a etapa estática somente com todos os módulos verificados e divergências explícitas. Não instalar.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
