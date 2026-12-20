# Medições e limites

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
