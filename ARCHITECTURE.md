# Arquitetura

O checkout ReignOS é independente. Na árvore Android ocupa vendor/reign. Os [manifestos](docs/SOURCES.md) fixam as dependências externas. A integração usa patches reversíveis para carregar build/reign.mk, preservar o launcher original e Quickstep, desconectar o atualizador da LineageOS, exigir configuração explícita de AVB no fogos e adicionar o fragmento via TARGET_KERNEL_CONFIG_EXT. O patch de produto também retira as substituições da descrição e fingerprint de fábrica. O impacto sobre compatibilidade exige teste. O patch de atualizações afeta toda a árvore dedicada.

- **ReignLauncher** é uma atividade HOME opcional com pesquisa por pacote ou nome, grade e lista, favoritos, relógio, modo compacto, informações e desinstalação com confirmação do sistema. As preferências ficam privadas. O carregamento usa executores encerrados com a atividade e cache de ícones limitado a 1,5 MiB. O acesso a pacotes usa consultas de launcher. Para desativar, selecionar a HOME original nas configurações do sistema de laboratório.
- **ReignMonitor** reúne bateria, memória e atalhos de privacidade, VPN, rede e energia. Usa APIs públicas. A atividade administrativa de consulta exige DUMP para chamadas externas. Atualiza ao abrir, sob demanda ou a cada cinco segundos enquanto em primeiro plano. Sair da tela remove os callbacks. Não concede root nem administra o firewall.
- **reignctl** é um executável Rust sob demanda. Coleta local, compara séries via ferramenta de host e analisa dados HWUI. Não há Binder próprio, daemon ou privilégios adicionais. [CLI](docs/CORE.md) e [método de avaliação](docs/BENCHMARKS.md).
- **Kernel** usa as configurações específicas do aparelho e um fragmento conservador. [Kernel e isolamento](docs/KERNEL.md), [carga e áudio](docs/HARDWARE.md).
- **Atualizações** funcionam por enquanto como validação no host. Nenhum serviço aplica pacotes. [Fronteira de confiança](docs/OTA.md).

O AVD testa os componentes sobre o sistema genérico do SDK. O produto Cuttlefish é outro alvo, sujeito a build integral. Apenas o produto fogos herda os HALs e o kernel do dispositivo. O projeto mantém o SystemUI, o escalonador e a política SELinux da base.

## Verificação de módulos fora do dispositivo

O workflow do kernel guarda Image, Module.symvers, inventário e metadados dos ELF. O leitor module_abi.py cruza esses dados com as listas da árvore fogos. Dois leitores independentes usam o mesmo verificador de símbolos e dependências para comparar artefatos oficiais. recovery_abi.py lê o ramdisk LZ4/newc de vendor_boot e vendor_abi.py lê a partição ext4 do payload autenticado. As dependências diretas vêm do ELF e as transitivas de modules.dep. Os três relatórios são evidências de análise estática. As imagens permanecem fora do controle de versão.

## Prévia 1

O Launcher usa a categoria de aplicativo e a indicação legada de jogo, com inversão opcional por componente. O Monitor usa Display e PowerManager em primeiro plano. A importação opcional de APKs pré-compilados é local e preserva os bytes assinados. O fluxo de build separado para fogos e Cuttlefish verifica o resultado pelo nome e hash esperado. Consulte o [guia de engenharia](docs/PREVIEW-1.md).

## Prévia 2

A Central de controle está no mesmo APK e processo do Launcher. As atividades Reign Root e Monitor compartilham o APK do Monitor. O produto mantém o Launcher3 para Quickstep e recuperação. A integração em Settings reside em um patch independente com o contrato de pacote validado antes de abrir a atividade. A política local opera apenas com negativas. Não há ponte de privilégios no kernel. O modo de memória do Core reutiliza o buffer entre amostras e evita o acesso aos drivers de bateria. Consulte o [guia](docs/PREVIEW-2.md).
