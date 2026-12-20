# Fila de execução

Ordem de prioridade. Um bloqueio permite avançar em tarefas independentes. Os critérios físicos dependem de laboratório autorizado.

| ID | Estado | Dependência e entrega verificável |
|---|---|---|
| 1 | Análise estática concluída em 50635442436 | Kernel d3802911. ELF, vermagic, CRC e dependências conferidos. Repetir a cada nova compilação. Testar carga real após 7. |
| 2 | Bloqueada no mapper.ranchu | Controle AOSP também aborta. Validar nova imagem corrigida. Repetir fluxo integral sem abortos e sem ocultar falhas. |
| 3 | Parcial | Snapshot, memória e frames do Core passaram no AVD 35. ARM64 compilado, sem execução física. Falta Soong com 5. |
| 4 | Validada em AVD 35 | Prévia 2 com oito telas e restauração da HOME em [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949). Confirmação local e reprodução da abertura em aplicativo validadas em [50661994129](https://github.com/taldoshawn/ReignOS/actions/runs/50661994129). Testar rotação e fontes ampliadas em AVD. Conferir Settings no produto com 5. |
| 5 | Bloqueada por capacidade | Validar build integral Cuttlefish em infraestrutura gratuita com armazenamento e RAM adequados. |
| 6 | Parcial | Sync mínimo passou. Scripts de init, módulos, 959 caminhos de vendor e duas cópias de firmware de toque conferidos. Cinco listas revisadas. Resolver diferenças em WfdCommon.jar e WfdService.apk, origem e licenças de vendor e firmware. |
| 7 | Depende de 1, 5, 6 | Referência inspecionada e reprovada na política local de AVB. Empacotar módulos, DTB, DTBO, ramdisks e boot. Exigir AVB, chaves externas e recuperação comprovada. |
| 8 | Medição inicial | 24 amostras, sem atingir 1 GB indisponível. Repetir em repouso e comparar com a LineageOS no mesmo aparelho de laboratório conforme docs/BENCHMARKS.md. |
| 9 | Apenas inspeção upstream | Após 7, testar OTA própria assinada, snapshots, rollback e canais separados. |
| 10 | Parcial | Launcher, Monitor, Central e regras locais. Faltam integração de privilégios, SystemUI, perfis de desempenho, privacidade ampliada e Desktop isolado. |
