# RETOMAR DAQUI

- Último marco concluído — comparação estática do kernel 50579333896 com 60 módulos de vendor e sete de recovery da OTA de 19/12/2026. Versões e dependências conferidas. Último commit técnico de referência 5ee005e.
- Tarefa atual — 1. Aguardar [kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) em fea3ae7 e [CI 50639238559](https://github.com/taldoshawn/ReignOS/actions/runs/50639238559) em 5ee005e. Não repetir enquanto ativos.
- Etapa exata — recuperar kernel-lab, descompactar em pasta nova e executar scripts/module_abi.py, scripts/vendor_abi.py e scripts/recovery_abi.py conforme BUILD.md. Arquivos de entrada Image, module-evidence.json, compiled-modules.txt e Module.symvers da mesma execução. Recriar vendor e vendor_boot da OTA fixada se necessário.
- Comandos — python3 scripts/resume.py, git fetch origin, git log -10 --oneline origin/main, gh run view 50635442436, python3 -m unittest discover -s tests, python3 scripts/audit.py.
- Testes aprovados — 27 testes Python locais e [AVD 35 50638482194](https://github.com/taldoshawn/ReignOS/actions/runs/50638482194). Reprovado [controle 37 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) sem ReignOS. Ver docs/TEST_RESULTS.md.
- Bloqueios — mapper.ranchu no AVD 37, capacidade insuficiente para Soong integral, licenças de vendor, assinatura e ausência de teste físico.
- Próxima ação — verificar conclusão dos dois jobs. Registrar relatórios sem binários e comparar hashes. Critérios de conclusão da etapa estática — mesmos 60 módulos, sete no recovery, zero divergências de símbolos, versões e dependências. Não instalar.

## Operação independente

Sem checkout, clone https://github.com/taldoshawn/ReignOS.git, entre em ReignOS e leia AGENTS.md. Cada conta usa acesso próprio. Consulte TASKS.md na ordem dada, PROGRESS.md e docs/TEST_RESULTS.md para evidências e BUILD.md para recuperar artefatos. Use só main, sem substituir histórico. O dispositivo é o XT2363-1 fogos RETBR. Não tocar no telefone nem publicar releases. Trabalhe sozinho por padrão.

Referências úteis — aac5a11 fixa árvores, 18c6696 compila o kernel, 8482a3d integra produtos, 99dc99d valida OTA, b817000 inclui frames e sincronização, 4be7cc5 adapta o teste de toque. A recuperação de artefatos e os testes do kernel estão em BUILD.md.
