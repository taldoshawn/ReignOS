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
