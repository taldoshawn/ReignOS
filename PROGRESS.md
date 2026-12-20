# Estado do ReignOS

## Abertura · 20/12/2026 · [PR 3](https://github.com/taldoshawn/ReignOS/pull/3)

O AVD 35 [50661994129](https://github.com/taldoshawn/ReignOS/actions/runs/50661994129) executou o código de [0ab2402](https://github.com/taldoshawn/ReignOS/commit/0ab240220018b25cdb15adfbb7e23aa8338d7f52). O teste de reprodução decodificou os 144 PNGs do ZIP em um app descartável. A comparação de 152.064 pixels RGB no quadro 90 não encontrou diferenças. A captura mostra o aplicativo de teste depois da inicialização do AOSP. A partida da imagem integrada continua pendente.

No mesmo ensaio, cancelar a confirmação manteve o histórico vazio. O Android confirmou a criação e a remoção de uma regra de bloqueio para `com.android.calendar`. A negação explícita e a volta à negação padrão persistiram após reiniciar o processo do Monitor. O teste removeu a credencial temporária. Reign Root continua sem conceder privilégios.

Na tela inicial Reign, o emulador registrou medianas de 2,841 GB disponíveis, 1,256 GB livres e 1,270 GB indisponíveis. O processo do Launcher teve PSS de 55,3 MiB. A meta de 1 GB indisponível e 2 GB livres permanece aberta.

Após essa rodada, o Core passou a distinguir a duração impossível no registro de frames do Launcher. A correção passou no host com o registro original e compilou para os dois alvos Android. Repetir o ensaio de interface com o novo Core ao testar rotação. Ver [análise](docs/BENCHMARKS.md).

## Prévia 2 · 20/12/2026

Revisão técnica [aa076c2](https://github.com/taldoshawn/ReignOS/commit/aa076c2a5a22485bc6653e8882be5e40376768f3) do [PR 2](https://github.com/taldoshawn/ReignOS/pull/2). Componentes [50657150199](https://github.com/taldoshawn/ReignOS/actions/runs/50657150199) e AVD 35 [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949) aprovados. A verificação das fontes [50655413219](https://github.com/taldoshawn/ReignOS/actions/runs/50655413219) passou em [2cdc401](https://github.com/taldoshawn/ReignOS/commit/2cdc40102a602cae4ce4f1c5a71627146c6e8a91), com os mesmos patches e referências.

A nova interface inclui a HOME, o Monitor, a Central e a gestão local de recusas. As fontes incluem um patch do Settings. O teste em AVD usa aplicativos avulsos. Na tela inicial Reign, as medianas foram 2,803 GB disponíveis, 1,200 GB livres e 1,308 GB indisponíveis. Veja [metodologia e limites](docs/BENCHMARKS.md) e [evidências](docs/TEST_RESULTS.md).

## Estado dos componentes

**Experimental, sem imagem instalável.** Main iniciada em 2b6f5b8. Desenvolvimento local no Cloud e no GitHub Actions gratuito. A sessão não acessou o telefone e não publicou releases.

| Componente | Maior evidência atingida |
|---|---|
| Plataforma LineageOS 24.0 | Manifestos validados, sync mínimo concluído, patches aplicados e revertidos. Sem ROM integral. |
| Kernel fogos 5.4.302 | Image ARM64 e 60 módulos compilados, ABI estática conferida com o vendor e o recovery oficiais. Sem boot nem teste físico. |
| Reign Core | Compilado em três alvos. Testes automáticos no Linux e execução virtual Android x86_64. Sem execução física ARM64. |
| Launcher e Monitor | APKs compilados e abertos em AVD Android 15 e 17. Fluxo de busca aprovado na API 35. |
| OTA | Autenticação, inspeção e extração da referência oficial testadas. Sem OTA própria. |
| Segurança | Reign Root com política local de negação. Elevação ausente. Sem validação física de SELinux, chaves, dados, rollback ou recuperação. |
| Demais funções | Central de controle no Launcher e patch das Opções do desenvolvedor. Outras funções em investigação. Ver ROADMAP.md. Nenhum ganho de memória ou bateria no fogos foi demonstrado. |

Veja [resultados](docs/TEST_RESULTS.md), [limitações](docs/KNOWN_ISSUES.md) e [continuidade](docs/SESSION_HANDOFF.md).

## Prévia 1 · 20/12/2026

GitHub Actions em [df86a25](https://github.com/taldoshawn/ReignOS/commit/df86a25cea15249e2f5dfa35dbdcbe38ce101c82). Componentes [50651751192](https://github.com/taldoshawn/ReignOS/actions/runs/50651751192) e Android 15 com KVM [50651649855](https://github.com/taldoshawn/ReignOS/actions/runs/50651649855). Na etapa anterior, 8fb7de7, foram conferidos componentes [50651148610](https://github.com/taldoshawn/ReignOS/actions/runs/50651148610), fontes [50651220569](https://github.com/taldoshawn/ReignOS/actions/runs/50651220569) e OTA [50651225578](https://github.com/taldoshawn/ReignOS/actions/runs/50651225578). [Roteiro de compilação](docs/PREVIEW-1.md). O pacote contém fontes de ReignOS, manifestos e patches. A árvore completa do Android, binários do fabricante, chaves, imagens e ferramentas externas ficam fora.

- Aplicativos 0.2.0-dev compilados. Biblioteca de jogos com ajuste manual, filtro e busca. Monitor com frequência da tela e estado térmico. O retorno ao Launcher3 foi conferido com foco e captura após o carregamento da interface no runner com KVM. A rodada local da API 35 tem falhas do sistema e não substitui uma aprovação de estabilidade.
- Importação local de Calculadora e Relógio verificada com os APKs da referência. Apenas a Calculadora foi instalada no AVD. O pacote de relógio preexistente foi preservado.
- Inspeção das imagens oficiais e dos arquivos de extração detectou bloqueios que impedem tratá-los como produto pronto. Scripts de build e validação de artefatos preparados. Teste Soong pendente nos dois alvos.

## Histórico de experimentos em ordem cronológica

A CI de componentes passou em 0a84fec. O teste completo do AVD Android 17 segue reprovado por aborto em mapper.ranchu após a navegação. Ver docs/TEST_RESULTS.md. O auditor de inventário conferiu 14.237 símbolos e os nomes dos sete módulos do recovery.

Em fea3ae7 foi enviado o coletor. Iniciadas [compilação do kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) e [CI 50635441122](https://github.com/taldoshawn/ReignOS/actions/runs/50635441122). Conferir gh run view 50635442436 antes de repetir. Recuperar module-evidence.json e Module.symvers do mesmo artefato.

CI 50635441122 aprovada. Implementado scripts/module_abi.py com quatro testes unitários adicionais. 23 testes Python passaram localmente. Validação de dados reais depende da execução 50635442436.
- CI [50635585790](https://github.com/taldoshawn/ReignOS/actions/runs/50635585790) aprovada em a20f435. Em 83c6dd5 iniciados [AVD 50635655500](https://github.com/taldoshawn/ReignOS/actions/runs/50635655500) e [CI 50635655068](https://github.com/taldoshawn/ReignOS/actions/runs/50635655068). Testar GLDMA e GLDMA2 desativados somente no AVD 37, exigir estabilidade do PID do system_server e ausência de aborto.

A verificação local de produtos passou nas revisões fixadas, incluindo aplicação, inspeção e reversão com git diff limpo nos dois modos. CI 50635655068 aprovada.

Passaram [integração 50635832390](https://github.com/taldoshawn/ReignOS/actions/runs/50635832390) e [CI 50635832044](https://github.com/taldoshawn/ReignOS/actions/runs/50635832044) em 889df6b. AVD 50635655500 falhou novamente. Ver KNOWN_ISSUES.md.

[50636048806](https://github.com/taldoshawn/ReignOS/actions/runs/50636048806) falhou com o mesmo aborto após a busca. CI [50636046181](https://github.com/taldoshawn/ReignOS/actions/runs/50636046181) aprovada. Próxima experiência do AVD isola GLDirectMem e Vulkan em conjunto com o alocador.

Verificação cruzada [registrada em JSON](docs/recovery-abi-18c6696.json) com a Image e Module.symvers de 50579333896 e o vendor_boot da OTA oficial de 19/12. Sete módulos de recovery, 583 versões de símbolos conferidas, uma dependência declarada, zero diferenças detectadas nesse escopo. Não houve carregamento. O teste dos 60 objetos da nova compilação é independente.

Em b7c094b, [50636364725](https://github.com/taldoshawn/ReignOS/actions/runs/50636364725) falhou mesmo com GLDirectMem e Vulkan desligados. [CI 50636363577](https://github.com/taldoshawn/ReignOS/actions/runs/50636363577) e [CI 50636513839](https://github.com/taldoshawn/ReignOS/actions/runs/50636513839) passaram. Próximo teste isola versão do host mantendo a imagem.

A [execução 50637370473](https://github.com/taldoshawn/ReignOS/actions/runs/50637370473) confirmou SDK 37 e falhou na instalação com espaço insuficiente em /data no AVD Google APIs. Aumentado o tamanho virtual no runner para 6 GiB. [CI 50637368618](https://github.com/taldoshawn/ReignOS/actions/runs/50637368618) e [CI 50637464257](https://github.com/taldoshawn/ReignOS/actions/runs/50637464257) passaram. scripts/resume.py testado com GitHub real, detectou os dois jobs ativos, recusou edições pendentes e aceitou árvore limpa. 25 testes Python locais.

Em ff35f07 a [CI 50638476737](https://github.com/taldoshawn/ReignOS/actions/runs/50638476737) passou. Acompanhar [controle API 37 sem ReignOS 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) e [fluxo API 35 50638482194](https://github.com/taldoshawn/ReignOS/actions/runs/50638482194). Host 37.4.4 reproduziu o aborto em 50638083878. Ver KNOWN_ISSUES.md.

API 35 aprovada e controle 37 reprovado sem ReignOS. Ver docs/TEST_RESULTS.md. CI [50638720404](https://github.com/taldoshawn/ReignOS/actions/runs/50638720404) aprovada. Extração local de vendor aprovada com --vendor. Em andamento a comparação de /lib/modules sem montar a imagem.

[CI 50638937042](https://github.com/taldoshawn/ReignOS/actions/runs/50638937042) passou em e50030e. scripts/vendor_abi.py passou com a Image de 50579333896, 60 módulos da partição vendor oficial, 4.292 versões, 61 dependências diretas e conferência transitiva de modules.dep. Passaram 27 testes Python. Comparar novamente com 50635442436.

[CI 50639038467](https://github.com/taldoshawn/ReignOS/actions/runs/50639038467) aprovada em 13c2a35. python3 scripts/kernel.py --fetch verificou 15 entradas. Encontradas referências para os sete módulos bloqueados nos três scripts de init do vendor. SHA-256 igual ao das fontes fixadas. Sem executar init.

[CI 50639145607](https://github.com/taldoshawn/ReignOS/actions/runs/50639145607) aprovada em a2f54f2. A comparação local de recovery também confirmou modules.load vazio, ordem de modules.load.recovery e dependências transitivas em /lib/modules/modules.dep no ramdisk autenticado.

Iniciada [CI 50639238559](https://github.com/taldoshawn/ReignOS/actions/runs/50639238559) em 5ee005e.

[Kernel 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) e [CI 50639238559](https://github.com/taldoshawn/ReignOS/actions/runs/50639238559) aprovados. Os três comandos de ABI de BUILD.md passaram localmente. [Relatórios](docs/TEST_RESULTS.md#kernel-arm64-em-fea3ae7). Image e Module.symvers idênticos aos da compilação anterior. python3 scripts/preflight.py --require-aosp reprovou por capacidade.

[CI 50639605225](https://github.com/taldoshawn/ReignOS/actions/runs/50639605225) aprovada em 8cf0929. Retomada encontrou cinco workflows com GitHub real. 28 testes Python. Catálogo oficial do SDK consultado novamente, AOSP x86_64 37.2 r8 e 37.0 r6 sem revisão posterior. Na tarefa 3, scripts/rust-android.sh passou nos dois alvos Android com Cargo e rustc direto. Corrigida a leitura hexadecimal do alinhamento ELF em Bash após falha na conversão por awk. Os quatro binários passaram e o controle com arquitetura trocada foi rejeitado.

[CI 50639693877](https://github.com/taldoshawn/ReignOS/actions/runs/50639693877) aprovada em 3227555. O verificador de produto passou em duas estruturas de teste locais com os APKs recompilados e as CLIs reais para ARM64 e x86_64. A troca do APK do Monitor pelo Launcher foi rejeitada. 20 verificações Java passaram. javac ainda avisa sobre APIs obsoletas. Sem imagem de produto Soong.

Em bd24c00 [CI 50639792665](https://github.com/taldoshawn/ReignOS/actions/runs/50639792665) aprovada e [regressão API 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042) iniciada.

Na tarefa 5, verificação de checkout completo implementada em scripts/sources.py e scripts/sync.sh. O manifesto composto apresentou 1.246 projetos. Os sete repositórios presentes no sync mínimo passaram individualmente. O teste negativo com --full-heads sobre a árvore mínima falhou em android ausente e não deixou relatório parcial. Teste de resolução de tag local, revisão divergente e projeto ausente passou. 29 testes Python. Falta testar a árvore integral.

Passaram [CI 50639979625](https://github.com/taldoshawn/ReignOS/actions/runs/50639979625) e [regressão API 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042). scripts/vendor_inventory.py passou conforme BUILD.md. 959 entradas de vendor presentes, 17 nomes de partição e duas cópias de firmware de toque conferidas. O relatório de recovery permaneceu idêntico após separar a descompressão compartilhada dos leitores de cabeçalho v3. 30 testes Python passaram.

## Troca de conta após 1420cd5

[CI 50640216312](https://github.com/taldoshawn/ReignOS/actions/runs/50640216312) aprovada. Na conferência final, scripts/resume.py encontrou os cinco workflows e nenhuma execução pendente. Os 30 testes Python passaram novamente. A última aprovação virtual foi na API 35. O problema na API 37 permanece aberto.
