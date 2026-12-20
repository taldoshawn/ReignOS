# Fila de execução

Ordem de prioridade. Um bloqueio permite avançar em tarefas independentes. Os critérios físicos dependem de laboratório autorizado.

| ID | Estado | Dependência e entrega verificável |
|---|---|---|
| 1 | Análise estática concluída em 50635442436 | Kernel d3802911. ELF, vermagic, CRC e dependências conferidos. Repetir a cada nova compilação. Testar carga real após 7. |
| 2 | Bloqueada no mapper.ranchu | Controle AOSP também aborta. Validar nova imagem corrigida. Repetir fluxo integral sem abortos e sem ocultar falhas. |
| 3 | Parcial | Core compilado. Build direto com rustc e inspeção ELF passaram nas duas arquiteturas Android. Snapshot e frames passaram no AVD 35. Validar build Soong com 5. |
| 4 | Patches e verificações de artefatos aprovados em estrutura de teste | Launcher e Monitor em APK. HOME do Launcher3 restaurada com foco no AVD 35. Rodada KVM aprovada em [50651649855](https://github.com/taldoshawn/ReignOS/actions/runs/50651649855). Testar módulos de produto com 5. |
| 5 | Bloqueada por capacidade | Validar build integral Cuttlefish em infraestrutura gratuita com armazenamento e RAM adequados. |
| 6 | Parcial | Sync mínimo passou. Scripts de init, módulos, 959 caminhos de vendor e duas cópias de firmware de toque conferidos. Cinco listas revisadas. Resolver diferenças em WfdCommon.jar e WfdService.apk, origem e licenças de vendor e firmware. |
| 7 | Depende de 1, 5, 6 | Referência inspecionada e reprovada na política local de AVB. Empacotar módulos, DTB, DTBO, ramdisks e boot. Exigir AVB, chaves externas e recuperação comprovada. |
| 8 | Medição inicial | Comparar memória, fluidez, carga, temperatura e autonomia sob o protocolo de docs/BENCHMARKS.md. |
| 9 | Apenas inspeção upstream | Após 7, testar OTA própria assinada, snapshots, rollback e canais separados. |
| 10 | Planejada | Evoluir Shell, privacidade, Desktop, personalização, Engine e administração conforme ROADMAP.md, após testes de segurança. |
