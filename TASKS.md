# Fila de execução

Ordem de prioridade. Um bloqueio permite avançar em tarefas independentes. Os critérios físicos dependem de laboratório autorizado.

| ID | Estado | Dependência e entrega verificável |
|---|---|---|
| 1 | 60 de vendor e 7 de recovery comparados, próprios em compilação | Kernel d3802911. Validar ELF, vermagic, CRC de símbolos e dependências de todos os .ko da mesma compilação contra Module.symvers e listas de boot e recovery. |
| 2 | Bloqueada no mapper.ranchu | Controle AOSP também aborta. Validar nova imagem corrigida. Repetir fluxo integral sem abortos e sem ocultar falhas. |
| 3 | Parcial | Core compilado. Snapshot e frames passaram no AVD 35. Validar build Soong com 5. |
| 4 | Patches validados em 889df6b | Launcher e Monitor em APK. Testar módulos de produto com 5 e fallback da HOME. |
| 5 | Bloqueada por capacidade | Validar build integral Cuttlefish em infraestrutura gratuita com armazenamento e RAM adequados. |
| 6 | Parcial | Sync mínimo passou. Conferir origem, licença e extração de vendor e firmware da revisão fogos. |
| 7 | Depende de 1, 5, 6 | Empacotar módulos, DTB, DTBO, ramdisks e boot. Exigir AVB, chaves externas e recuperação comprovada. |
| 8 | Medição inicial | Comparar memória, fluidez, carga, temperatura e autonomia sob o protocolo de docs/BENCHMARKS.md. |
| 9 | Apenas inspeção upstream | Após 7, testar OTA própria assinada, snapshots, rollback e canais separados. |
| 10 | Planejada | Evoluir Shell, privacidade, Desktop, personalização, Engine e administração conforme ROADMAP.md, após testes de segurança. |
