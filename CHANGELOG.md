# Alterações sem lançamento

## Abertura e ensaio Android · 20/12/2026

- A coroa ganha contorno, dobras e um reflexo na base. As sete letras são desenhadas pelo gerador no computador de compilação.
- A compilação seleciona a nova abertura e verifica o arquivo nas saídas do produto e no pacote de origem das imagens, inclusive a variante escura.
- O emulador recebe um reprodutor de teste descartável após as oito medições de memória. O fluxo de regras locais usa uma credencial temporária exclusiva do AVD e mantém o acesso root desativado.

## Prévia 2 · 0.3.0-dev · 20/12/2026

- Nova tela inicial com dock de quatro posições, arte vetorial, gestos, temas, ícones opcionais e controle de movimento. O limite do cache de ícones passou de 4 para 1,5 MiB.
- Central de controle com volume de mídia, brilho da janela e atalhos para painéis Android. Monitor com cartões interativos, histórico e leitura sob demanda.
- Reign Root com inspeção de pacotes, bloqueios locais, histórico limitado e integração protegida às Opções do desenvolvedor via patch. Sem elevação.
- Animação de abertura opcional com coroa e nome vetoriais. O gerador produz os quadros em Java e o teste confere o recurso de produto.
- Coleta de memória em Rust e fluxo no AVD 35 para avaliar processos e RAM disponível em oito estados. [Guia da prévia](docs/PREVIEW-2.md).

## Histórico

- Base lineage-24.0 congelada, validação de dependências e patches reversíveis para fogos e Cuttlefish.
- Reign Launcher e Monitor compilados com chave de teste temporária. Corrigido toque em itens reciclados.
- Reign Core em Rust para Linux e Android, séries JSONL, comparador e análise de quadros HWUI.
- Kconfig conservador e compilação ARM64 do kernel. Inspeção de OTA e bloqueio por flags AVB.
- CI de componentes, fontes, kernel, imagens e AVD. Nenhuma release publicada.
- Continuidade em oito arquivos na raiz com conferência de main e Actions por scripts/resume.py.
- Comparação da ABI e das dependências de módulos de laboratório, vendor e recovery. Leitura local da partição vendor autenticada.
- Controle AOSP independente da instalação do ReignOS, regressão na API 35 e inspeção de estabilidade do system_server.

## Prévia 1 · 20/12/2026

- A seleção do produto usa a árvore Android conferida e rejeita um alvo ausente sem invocar a sincronização automática do LineageOS.
- O teste de HOME verifica se o launcher voltou à tela antes da captura. Também aguarda a troca de papel mesmo quando o sistema retorna uma resposta vazia ou exibe o seletor por alguns instantes. Falhas no ADB, seletor persistente ou ausência de foco continuam reprovando o teste.

- Launcher e Monitor 0.2.0-dev com biblioteca de jogos, leitura de frequência de tela, estado térmico, economia e acesso às configurações de HOME.
- Teste de restauração do launcher no AVD 35 e comando de laboratório local.
- Inventário de cinco listas de extração, inclusive operadoras, rádio FM e arquivos de Wi-Fi Display.
- Inspeção das nove imagens da cadeia AVB, cabeçalhos de boot v3, DTB e tabela DTBO.
- Importação opcional de Calculadora e Relógio da referência assinada, com validação de conteúdo antes e depois do build.
- Preparação do build integrado para Cuttlefish e fogos com configuração local da chave AVB.
- Ajustes após os ensaios locais para esperar o provisionamento do Android, usar recursos explícitos de português e ler a frequência mesmo antes de anexar a primeira janela.
