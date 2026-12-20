# RETOMAR DAQUI

- Último marco concluído — análise estática do [kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) em fea3ae7. 60 módulos próprios, 60 de vendor e sete de recovery da referência aprovados. Relatórios em docs/abi-50635442436. Último commit técnico de referência bd24c00.
- Tarefa 2 bloqueada pelo catálogo AOSP sem nova revisão. Tarefa atual — 5, conferir a composição completa antes de Soong em scripts/sources.py e scripts/sync.sh. Para 2, identificar uma revisão de imagem do SDK que corrija a leitura de buffer pelo mapper.ranchu. Consultar KNOWN_ISSUES.md antes de repetir experimentos. Arquivos .github/scripts/virtual.sh, .github/workflows/virtual.yml e docs/CI.md.
- Builds em andamento — acompanhar [regressão API 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042). [CI 50639238559](https://github.com/taldoshawn/ReignOS/actions/runs/50639238559) aprovada.
- Comandos — python3 scripts/resume.py, git fetch origin, git log -10 --oneline origin/main, gh run view 50635442436, python3 -m unittest discover -s tests, python3 scripts/audit.py.
- Testes aprovados — 27 testes Python locais e [AVD 35 50638482194](https://github.com/taldoshawn/ReignOS/actions/runs/50638482194). Reprovado [controle 37 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) sem ReignOS. Ver docs/TEST_RESULTS.md.
- Bloqueios — mapper.ranchu no AVD 37, capacidade insuficiente para Soong integral, licenças de vendor, assinatura e ausência de teste físico.
- Próxima ação — comparar o catálogo oficial do SDK com AOSP 37.2 r8. Se houver correção, fixar a revisão e executar gh workflow run virtual.yml -f api=37 -f control=true. Critério de conclusão — controle e fluxo completo com foco, busca, Core, PID estável e log sem aborto. Se bloqueado, avançar em 3 e 4 com testes independentes de Soong e no planejamento de capacidade de 5. Não repetir a mesma matriz.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
