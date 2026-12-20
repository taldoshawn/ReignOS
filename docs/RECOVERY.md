# Segurança e recuperação

Na Prévia 2, a Central de controle respeita o brilho de cada janela e altera o volume real de mídia. Feche a atividade e restaure o volume pela interface do AVD. Para descartar as regras e o histórico locais, remova o Monitor do AVD descartável. O fluxo de CI grava a HOME original antes dos testes e tenta restaurá-la inclusive em caso de falha. O descarte do AVD não é uma verificação de recuperação física.

Não há procedimento validado para instalar ou migrar sem apagar dados. O telefone principal permanece fora dos testes. Não grave Image, boot, vendor_boot, dtbo ou vbmeta. Não altere o slot, a criptografia, o recovery, o firmware ou o estado do bootloader. O ZIP oficial usado como referência não restaura necessariamente a instalação modificada do proprietário.

A/B compartilha dados. Snapshots Virtual A/B têm estado de atualização e mesclagem. O outro slot não é um backup independente. A troca de chaves pode impedir atualização ou inicialização, inclusive de aplicativos assinados com a chave anterior. Não tente contornar essas verificações.

Nos testes virtuais, recrie o AVD descartável. Na árvore de fontes, use a reversão descrita em BUILD.md. Para ensaio físico futuro, exigir aparelho reserva, backup externo com restauração ensaiada, credenciais e códigos de recuperação guardados pelo proprietário, firmware e ferramentas oficiais compatíveis com SKU e anti-rollback e uma estação de resgate disponível. Interromper diante de dúvida sobre partições, chave ou versão. Validar primeiro instalação limpa, depois reinicializações, perda de energia durante atualização, retomada e recuperação. Não há recomendação de uso diário sem os testes do ROADMAP.

O teste de retorno à HOME do AVD verifica a seleção do launcher. Não testa o recovery de fogos. A conferência do DTB, dos cabeçalhos v3 e da tabela DTBO também não comprova a capacidade de recuperação de um aparelho.
