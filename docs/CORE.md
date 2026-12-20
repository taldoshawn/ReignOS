# Reign Core · leituras sob demanda

`reignctl` coleta diagnósticos locais. Uma captura termina imediatamente. A série pede duração limitada, permite interrupção com Ctrl+C e libera os recursos ao sair. Não há daemon, rede, gravação em sysfs, elevação de privilégio, pacote de terceiros ou alteração de perfis. A saída só é gravada se o operador a redirecionar. Omita o módulo da lista de pacotes para desativá-lo numa compilação da ROM.

## Compilação

Linux x86_64 com GCC, binutils, Python 3 e rustup. A partir da raiz, use a mesma versão do compilador da CI.

```sh
export RUSTUP_TOOLCHAIN=1.89.0
rustup toolchain install "$RUSTUP_TOOLCHAIN" --profile minimal --component rustfmt,clippy \
  --target aarch64-linux-android,x86_64-linux-android
bash scripts/rust-check.sh
scripts/rust-benchmark.py overhead --count 30
```

Para os executáveis Android, configure o NDK r29 no SDK. O 30 no nome do compilador é a API mínima usada para vincular o binário.

```sh
sdkmanager --install "ndk;29.0.14206865"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/29.0.14206865"
bash scripts/rust-android.sh
bash scripts/rust-android.sh x86_64-linux-android
```

Os alvos geram `reign/core/target/<tripla>/release/reignctl`. O script verifica arquitetura, interpretador e libc no ELF. A versão host fica em `reign/core/target/release/reignctl`. O módulo Soong de `reign/core/Android.bp` permite solicitar `m reignctl` quando incluído numa árvore Android. A compilação Soong ainda precisa de validação na árvore completa e pode usar outro compilador e política de otimização.

## Medição

```sh
cli=reign/core/target/release/reignctl
"$cli" snapshot
"$cli" sample 60 1000 > captura.jsonl
# Após registrar duas rodadas equivalentes no mesmo ambiente
scripts/rust-benchmark.py compare base.jsonl candidata.jsonl
```

O intervalo em milissegundos admite 250 a 60.000 e a contagem vai de 1 a 3.600. Cada linha é um objeto JSON de esquema 1 com hora Unix em ms. O relógio monotônico controla o intervalo. O custo da coleta pode estender o período. Os dados vêm de leituras sucessivas. O código de saída 2 indica argumentos inválidos, 1 indica erro de leitura essencial ou escrita e 0 indica sucesso ou encerramento do leitor do pipe.

| Fonte | Interpretação |
| --- | --- |
| `/proc/meminfo` | MemTotal é obrigatório. MemTotal menos MemAvailable estima memória indisponível para novas alocações. Não somar cache ou slab novamente. Em contêineres o total pode exceder a cota. |
| `/proc/self/smaps_rollup` | RSS e PSS do coletor. USS aproximada por Private_Clean + Private_Dirty. São valores instantâneos, sem garantia de capturar o pico. |
| `/proc/pressure/memory` | Fração percentual de tempo de espera some e full em médias de 10, 60 e 300 segundos. |
| `/proc/vmstat` | Contadores cumulativos de falhas maiores, páginas de swap e OOM do kernel. OOM não contabiliza as decisões do LMKD. |
| `/sys/block/zram0/mm_stat` | Primeiros três campos em bytes, correspondentes a tamanho original, comprimido e consumo físico da primeira unidade. |
| `/sys/class/power_supply/battery` | µV, µA, décimos de °C e capacidade em %. Potência líquida estimada em mW por tensão × corrente ÷ 10⁹, truncada. O sinal é o informado pelo driver. A potência de entrada do carregador exige outro instrumento. |

Sem suporte, permissão ou valor válido, a métrica opcional aparece como `null`. Preserve SELinux. Não converta ausência em zero. Os dados ainda não incluem GPU, PSS agregado por aplicativo ou eventos do LMKD.

## Comparação

Colete em condições iguais de carga, temperatura, memória reservada, aplicativos, rede, taxa de atualização, tela e tempo após o boot. Não limpe cache. Use o mesmo executável, duração e intervalo em ambos os sistemas. Repita após inicializações independentes. A ferramenta exige pelo menos duas amostras, mesmo MemTotal, mesma contagem, tempos crescentes e diferença de duração até 10%. Ela calcula mediana e p95 por posto mais próximo. O delta é a mediana candidata menos a mediana de referência e fica nulo quando uma das leituras falta. Diferenças entre os sistemas exigem também verificar notificações, multitarefa e pressão de memória. Não inferir ganho com uma única rodada.

`overhead` mede tempo de parede de cada processo, incluindo a criação pelo Python, leitura e saída. Na sessão inicial, 30 execuções do binário Linux x86_64 de 406.256 bytes deram mediana de 0,716 ms e p95 de 1,332 ms. As medianas de PSS, RSS e USS do coletor foram 519, 1.128 e 484 KiB. Estes resultados descrevem o host Cloud e não demonstram economia no Moto G34.

A partir de b817000, o comando frames recebe por stdin até 4 MiB de FrameStats de dumpsys gfxinfo. A leitura falha para seções incompletas ou sem quadro elegível. Consulte [benchmarks](BENCHMARKS.md) para interpretação e medições após essa mudança.

O script rust-android.sh também compila src/main.rs com rustc direto, edição 2021, sem depender de variáveis do Cargo. scripts/check-core-elf.sh inspeciona ambas as saídas com readelf. Exige arquitetura e linker corretos, pilha sem execução, RELRO, NOW, PIE e segmentos LOAD com alinhamento de pelo menos 16 KiB, sem escrita e execução simultâneas. Rejeita RPATH, RUNPATH e TEXTREL dinâmicos. Este teste de alinhamento não altera as páginas de 4 KiB do kernel fogos e não comprova execução em outro kernel. Repetir no binário real do produto depois de Soong.

## RAM no Reign Core

Com a CLI de cada plataforma, use `reignctl memory` para uma leitura ou `reignctl memory 60 1000 > memoria.jsonl` para um minuto de amostras. O primeiro registro é imediato. A série aceita entre 1 e 3.600 leituras e intervalos de 250 a 60.000 ms. Interrompa com Ctrl+C. A coleta termina sem deixar um serviço residente. O coletor reutiliza a memória de saída, interpreta meminfo e smaps_rollup em uma passagem por arquivo e dispensa a leitura dos drivers de bateria. Os campos de bateria ficam nulos por compatibilidade com o comparador de séries existentes. Não há alteração de LMKD, ZRAM, cache ou processos.

A saída usa JSONL de esquema 1 e `source` igual a `memory`. MemTotal é a RAM visível ao kernel. MemAvailable é uma estimativa de quanto o sistema consegue disponibilizar para aplicações. MemFree constitui uma leitura separada. A diferença MemTotal − MemAvailable aparece em `estimated_unavailable_kib` e `mem_unavailable_kib`. Inclui toda a carga do sistema e dos apps. Não representa o consumo isolado do Android. Para essa análise, confira também o PSS dos processos, a pressão PSI e os eventos de LMKD. A leitura de KReclaimable já inclui SReclaimable. Somar esses campos ao valor de MemAvailable contaria memória em duplicidade.

As metas usam GB decimais e o cálculo considera a resolução de 1.024 bytes de meminfo.

- `target_available_2gb` exige ao menos 1.953.125 KiB disponíveis.
- `target_unavailable_1gb` exige no máximo 976.562 KiB indisponíveis.
- `target_both` indica o cumprimento simultâneo na amostra.
- `available_shortfall_kib` e `unavailable_excess_kib` medem as distâncias respectivas em KiB. Descrevem duas condições sobre a mesma RAM e não devem ser somadas.
- Se faltar uma estimativa válida de MemAvailable, os indicadores ficam nulos. A memória livre e o cache não substituem o dado. MemTotal ausente, repetido ou zero constitui erro.

O modo também preserva os campos já documentados de swap, ZRAM0 em bytes, PSI em porcentagem, páginas de memória e PSS do próprio processo. Os campos opcionais indisponíveis ficam nulos. Para comparar séries de mesmo ambiente, use `python3 scripts/rust-benchmark.py compare base.jsonl candidata.jsonl`. Calcule as metas no mesmo intervalo de repouso da referência, em diversas inicializações. O Monitor no Android usa a API do framework e pode divergir do instante e da metodologia do kernel.

### Validação local em 20/12/2026

Na árvore do ReignOS, passaram `bash scripts/rust-check.sh` com 12 testes, formatação, Clippy, CLI, JSON e comparador, além de `bash scripts/rust-android.sh` e `bash scripts/rust-android.sh x86_64-linux-android` com NDK r29, Cargo, rustc e inspeção ELF. Um ensaio Linux x86_64 conferiu 12 amostras de 250 ms e validou os limites em bytes e a compatibilidade com o comparador. Nessa série, o PSS mediano do coletor foi 533 KiB. Em 100 processos separados com `memory`, o PSS mediano foi 473 KiB, o tempo mediano incluindo criação do processo foi 1,018 ms e o p95 foi 1,697 ms. Executável Linux de 430.832 bytes. O host não apresentou PSI nem mm_stat de ZRAM0, registrados como nulos. Esses dados medem o coletor no Linux e não demonstram economia de RAM na ROM ou no Moto G34.

## Duração de quadro incompatível com a captura

O comando `frames` procura o campo `Uptime` em milissegundos fora das seções de quadros. Quando há uma leitura válida, descarta durações de quadro maiores que o tempo de atividade inteiro do Android, com margem de 1 ms para arredondamento. A contagem `beyond_uptime` faz parte de `excluded`. Sem um tempo válido, mantém as verificações anteriores. Um quadro lento continua na amostra mesmo quando ultrapassa vários períodos de atualização da tela.

Para repetir a análise depois de baixar e extrair o artefato da API 35, defina `evidence` como o diretório extraído e execute após compilar no host.

```sh
reign/core/target/release/reignctl frames < "$evidence/ReignLauncher.frames"
reign/core/target/release/reignctl frames < "$evidence/ReignMonitor.frames"
```
