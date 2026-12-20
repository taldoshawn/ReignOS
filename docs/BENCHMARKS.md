# Medições e limites

## Prévia 2 em KVM · 20/12/2026

Execução [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949). Emulador x86_64 da API 35, imagem AOSP r2, 4096 MiB configurados e 4014864 KiB visíveis ao kernel. O teste aguarda foco, espera três segundos e coleta três leituras de memória a intervalos de um segundo em cada tela. O PSS proporcional de cada processo vem de uma chamada separada a dumpsys. A coluna do aplicativo abrange o processo inteiro em primeiro plano. Central e Início compartilham um processo, assim como Monitor e Reign Root. Não some as linhas.

| Tela | Disponível (GB) | Livre (GB) | Indisponível (GB) | PSS do app (MiB) | PSS SystemUI (MiB) | Metas simultâneas |
|---|---:|---:|---:|---:|---:|---:|
| Launcher3 inicial | 2,733 | 1,131 | 1,378 | 129,2 | 100,0 | 0/3 |
| Início Reign | 2,803 | 1,200 | 1,308 | 55,9 | 98,7 | 0/3 |
| Jogos | 2,784 | 1,181 | 1,327 | 27,8 | 94,5 | 0/3 |
| Busca | 2,793 | 1,195 | 1,318 | 29,7 | 95,1 | 0/3 |
| Monitor | 2,846 | 1,252 | 1,265 | 17,8 | 97,9 | 0/3 |
| Reign Root | 2,885 | 1,287 | 1,227 | 19,2 | 94,0 | 0/3 |
| Central | 2,829 | 1,234 | 1,282 | 29,8 | 94,3 | 0/3 |
| Launcher3 restaurado | 2,834 | 1,237 | 1,277 | 63,1 | 94,1 | 0/3 |

Na tela inicial Reign, as medianas foram 2,803 GB disponíveis, 1,200 GB livres e 1,308 GB indisponíveis. Em 24 amostras, 24 atingiram 2 GB disponíveis, 0 atingiram 2 GB livres e 0 ficaram dentro de 1 GB indisponível. A combinação de disponibilidade e limite de uso passou em 0/24. O sistema apresentou PSI de memória em 0/24 amostras e tamanho físico da ZRAM em 0/24. Ausência de leitura não significa zero.

A coluna disponível é MemAvailable, que inclui páginas recuperáveis. A coluna livre é MemFree. A coluna indisponível estima MemTotal menos MemAvailable, incluindo os aplicativos. Cada coluna de RAM apresenta a mediana sem arredondamento prévio. O Monitor consulta a API Android em outro instante e pode mostrar outro valor. As amostras não equivalem a repouso estabilizado. A restauração do Launcher3 no mesmo boot mostra por que uma diferença pontual de PSS ou RAM não prova economia frente à LineageOS.

Para reproduzir a tabela, extraia o ZIP do teste em uma pasta e execute `python3 scripts/avd_report.py PASTA`. O relatório confere a ordem das telas, as amostras, os limites em bytes, o resumo e o PSS. Dos quadros HWUI com prazo, 15/15 do Launcher e 7/7 do Monitor terminaram atrasados. A amostra curta de abertura com renderização por software não comprova fluidez no aparelho.

## Medições anteriores

Em b817000, 30 processos Linux x86_64 iniciados no Cloud por scripts/rust-benchmark.py overhead --count 30 deram mediana de 0,882 ms e p95 de 2,171 ms incluindo criação. Executável de 426.736 bytes. Medianas de PSS 509 KiB, RSS 1.098 KiB e USS aproximada 454 KiB. O ensaio anterior à inclusão de FrameStats está em CORE.md.

Na execução [API 35](https://github.com/taldoshawn/ReignOS/actions/runs/50579429789) dumpsys meminfo registrou PSS de 22.326 KiB para Monitor e 35.362 KiB para Launcher. RSS de 142.848 e 173.204 KiB. Uma leitura de reignctl no mesmo AVD registrou MemTotal 3.048.984 KiB, MemAvailable 1.874.760 KiB e swap usada 35.072 KiB. PSI e ZRAM física indisponíveis para o processo. São amostras de abertura em hardware virtual. Não medem repouso, economia, bateria real ou desempenho do Moto G34.

Para analisar uma captura existente de dumpsys gfxinfo PACOTE framestats, use o comando abaixo.

```sh
reign/core/target/release/reignctl frames < ReignMonitor.frames
```

O cálculo mede FrameCompleted menos IntendedVsync, ignora flags não nulas e tempos inválidos, informa exclusões e compara com FrameDeadline quando disponível. Os percentis usam posto mais próximo. Não são FPS apresentados nem uma medida completa de jogos com SurfaceView. Uma captura API 37.0 da execução 50579953210 forneceu 11 quadros válidos e um excluído. O sistema virtual sofreu falha gráfica nessa rodada, tornando-a útil apenas para testar a leitura.

## Protocolo físico pendente

Comparar LineageOS original e candidata no mesmo SKU de laboratório com a mesma carga, brilho, rede, temperatura, frequência de tela, aplicativos e tempo após inicialização. Fazer pelo menos três inicializações independentes por condição. Aguardar dez minutos, registrar 60 amostras a cada segundo, repetir com multitarefa, notificações, navegação e jogo sustentado. Usar as instruções de CORE.md para comparar séries e guardar a revisão e condições junto aos resultados. Registrar separadamente LMKD, memória gráfica, PSS por aplicativo, temperatura e tempo de quadros. Não forçar limpeza de cache nem encerrar apps para reduzir o número. As metas de 1,3 GB até 500–700 MB são hipóteses. Nenhuma foi demonstrada.

## Prévia 1 em TCG

O AVD API 35 relatou 2.532.432 KiB de memória total no primeiro snapshot. Sistema e apps compartilham recursos virtuais, sem aceleração de CPU. Não comparar seus tempos ou suas leituras sintéticas de energia com o SM6375. O Monitor distingue Hz da tela de FPS do jogo.
