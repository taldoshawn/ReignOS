# Evidências de validação

## Abertura · 20/12/2026 · [PR 3](https://github.com/taldoshawn/ReignOS/pull/3)

O AVD 35 [50661994129](https://github.com/taldoshawn/ReignOS/actions/runs/50661994129) executou o código de [0ab2402](https://github.com/taldoshawn/ReignOS/commit/0ab240220018b25cdb15adfbb7e23aa8338d7f52). O teste de reprodução decodificou os 144 PNGs do ZIP em um app descartável. A comparação de 152.064 pixels RGB no quadro 90 não encontrou diferenças. A captura mostra o aplicativo de teste depois da inicialização do AOSP. A partida da imagem integrada continua pendente.

No mesmo ensaio, cancelar a confirmação manteve o histórico vazio. O Android confirmou a criação e a remoção de uma regra de bloqueio para `com.android.calendar`. A negação explícita e a volta à negação padrão persistiram após reiniciar o processo do Monitor. O teste removeu a credencial temporária. Reign Root continua sem conceder privilégios.

A primeira execução [50661343203](https://github.com/taldoshawn/ReignOS/actions/runs/50661343203) perdeu o foco da prévia depois de renderizar o quadro final. O reprodutor passou a manter a barra de navegação do AVD e deixou de solicitar o modo imersivo. Nenhuma verificação de foco foi retirada.

- Depois do teste virtual, o analisador Rust foi corrigido para registrar durações impossíveis. A nova análise das amostras originais passou no host. Os binários Android x86_64 e ARM64 foram recompilados e conferidos estaticamente. A execução virtual citada usou o analisador anterior.
- Artefato original da rodada aprovada com SHA-256 `004a6a6f2a4eb1c321f3f2c7e1d71c387908dac8e189b0e2588f1ed6ee6de168`. As capturas e o relatório podem ser reproduzidos conforme o [guia da abertura](ABERTURA.md).
- Passaram 68 testes Python, 31 verificações Java do Launcher, 26 de regras locais e 14 testes Rust no host. O verificador RGB aceitou o quadro correto e rejeitou o quadro 99.
- Na tela inicial Reign, o emulador registrou medianas de 2,841 GB disponíveis, 1,256 GB livres e 1,270 GB indisponíveis. O processo do Launcher teve PSS de 55,3 MiB. A meta de 1 GB indisponível e 2 GB livres permanece aberta. Veja as [oito telas medidas](BENCHMARKS.md).

## Prévia 2 · 20/12/2026

Revisão técnica [aa076c2](https://github.com/taldoshawn/ReignOS/commit/aa076c2a5a22485bc6653e8882be5e40376768f3) do [PR 2](https://github.com/taldoshawn/ReignOS/pull/2). Componentes [50657150199](https://github.com/taldoshawn/ReignOS/actions/runs/50657150199) e AVD 35 [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949) aprovados. A verificação das fontes [50655413219](https://github.com/taldoshawn/ReignOS/actions/runs/50655413219) passou em [2cdc401](https://github.com/taldoshawn/ReignOS/commit/2cdc40102a602cae4ce4f1c5a71627146c6e8a91), com os mesmos patches e referências.

- A primeira [checagem de fontes](https://github.com/taldoshawn/ReignOS/actions/runs/50654811836) encontrou uma mudança em Settings. Conferimos os dois diálogos de biometria, atualizamos a revisão, aplicamos e revertemos os patches nos dois modos. A [verificação isolada do controlador](PREVIEW-2.md) usou duas anotações simuladas. Não houve compilação integral do Settings.
- Localmente passaram 61 testes Python, 31 verificações Java do Launcher, 26 das regras administrativas e 12 testes Rust. O [gerador de abertura](PREVIEW-2.md#abertura-opcional) foi validado com JDK 17 e 21. O teste de produto simulado recusou o ZIP alterado antes de empacotar. Não houve teste da animação no boot. Os APKs foram compilados e assinados com chaves temporárias. O Core foi compilado para Android ARM64, Android x86_64 e Linux x86_64.
- O emulador local sem aceleração ficou indisponível após falhas do SystemUI. Na nuvem, o processo de emulação da [primeira rodada](https://github.com/taldoshawn/ReignOS/actions/runs/50654773993) registrou SIGSEGV e perda do ADB. Limitamos a superfície de fundo a 420 × 900, trocamos a reprodução por bitmap e usamos swangle na API 35. Sem isolamento da causa.
- A rodada [50655389610](https://github.com/taldoshawn/ReignOS/actions/runs/50655389610) passou, mas a imagem da Central mostrou cartões altos demais. Corrigimos a altura do cabeçalho e o espaçador horizontal. A solicitação [50656323764](https://github.com/taldoshawn/ReignOS/actions/runs/50656323764) ficou em fila sem receber executor na primeira verificação. Na revisão mais recente [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949), o teste também exigiu Internet, Bluetooth, painel de som e VPN com área visível.
- O teste final conferiu HOME, Jogos, lista, busca pelo pacote, abertura do Monitor, Reign Root desativado, Central e retorno ao Launcher3 com foco. SELinux Enforcing, system_server estável e sem eventos de ANR ou queda detectados pelo fluxo. O acesso a Reign Root foi feito pelo shell do AVD. A entrada nas configurações ainda exige o produto integrado.
- O artefato inclui oito telas medidas e uma captura auxiliar de partida. SHA-256 do ZIP original `d2567859f3b32d0521d4cf02016dd93de7982a49f65a307a1021c7aae549f524`. Os resultados de frames no Android coincidiram com o recálculo no host. Dos quadros HWUI com prazo, 15/15 do Launcher e 7/7 do Monitor terminaram atrasados. A amostra curta de abertura com renderização por software não comprova fluidez no aparelho.
- Na tela inicial Reign, as medianas foram 2,803 GB disponíveis, 1,200 GB livres e 1,308 GB indisponíveis. Em 24 amostras, 24 atingiram 2 GB disponíveis, 0 atingiram 2 GB livres e 0 ficaram dentro de 1 GB indisponível. A combinação de disponibilidade e limite de uso passou em 0/24. Veja [as oito medições](BENCHMARKS.md). Não houve teste de boot do ReignOS nem execução no fogos.

## Histórico da Prévia 1

## GitHub Actions · 20/12/2026

GitHub Actions em [df86a25](https://github.com/taldoshawn/ReignOS/commit/df86a25cea15249e2f5dfa35dbdcbe38ce101c82). Componentes [50651751192](https://github.com/taldoshawn/ReignOS/actions/runs/50651751192) e Android 15 com KVM [50651649855](https://github.com/taldoshawn/ReignOS/actions/runs/50651649855). Na etapa anterior, 8fb7de7, foram conferidos componentes [50651148610](https://github.com/taldoshawn/ReignOS/actions/runs/50651148610), fontes [50651220569](https://github.com/taldoshawn/ReignOS/actions/runs/50651220569) e OTA [50651225578](https://github.com/taldoshawn/ReignOS/actions/runs/50651225578).

- A compilação de componentes e as verificações passaram. A validação de fontes passou, incluindo os patches de produto. O teste do seletor de produto usa uma árvore simulada e exige falha sem sincronizar quando o alvo não existe. As verificações locais passaram com 50 testes Python, 26 asserções Java e ShellCheck em nível de erro.
- Na primeira rodada com KVM [50651112734](https://github.com/taldoshawn/ReignOS/actions/runs/50651112734), o log registrou o Launcher3 em foco enquanto a captura ainda mostrava o Monitor. A correção aguarda uma árvore de interface cujo nó raiz pertença ao pacote esperado e confirma o foco novamente. Dois testes cobrem a janela anterior e a interface ausente. A nova execução [50651649855](https://github.com/taldoshawn/ReignOS/actions/runs/50651649855) verificou busca, abertura do Monitor, restauração da HOME e estabilidade do processo de sistema. As quatro capturas foram conferidas.
- SHA-256 do ZIP de evidências do emulador 50651649855, conferido após baixar pelo GitHub, `fe314fc879b8d60aedc475b0f36adc019f1b8e723ebf080db975e9f31e953185`. O Launcher ultrapassou o prazo de renderização em 14 de 18 quadros válidos e o Monitor em 16 de 18. A amostra curta com inicialização em um emulador mede o fluxo funcional e não permite concluir que a interface está fluida no aparelho.
- A verificação da OTA de referência passou porque identificou e sinalizou o bloqueio esperado de AVB com flags 3. Os arquivos WfdCommon.jar e WfdService.apk da imagem final podem ter sido reempacotados ou assinados pelo build. Os hashes do material de extração continuam obrigatórios.
- O escopo da automação é a compilação de módulos avulsos e a validação das referências. Não houve geração de boot.img do ReignOS, build Soong completo ou inicialização física. O kernel 5.4 foi avaliado em uma rodada anterior.

## Ensaio local · Prévia 1 · 20/12/2026

Base pública 61afede. Série local até a3e7c9e. Esta etapa foi executada localmente antes das rodadas do GitHub. As rodadas públicas abaixo pertencem às respectivas revisões anteriores.

| Verificação | Resultado e limite |
|---|---|
| Host | 17,71 GiB livres no início, 9,73 GiB de RAM e sem KVM. O teste de capacidade para Android integral reprovou. |
| Código | 43 testes Python, 26 verificações Java e 9 testes Rust aprovados. Formatação, Clippy, ShellCheck em nível de erro e auditoria executados. |
| Artefatos | Dois APKs com assinaturas efêmeras, CLI Rust para Linux e dois Android. As verificações de empacotamento em diretórios de teste passaram em ARM64 e x86_64. Sem execução ARM64 ou validação Soong. |
| Integração | Aplicação e reversão em árvores fixadas, nos modos virtual e fogos. Variáveis de placa verificadas em GNU Make isolado com dependências alheias simuladas. Não comprova um build. |
| Referência | OTA LineageOS de 19/12 autenticada. Nove imagens conferidas. [Cadeia AVB](avb-reference-20261219.json) com assinatura válida e política reprovada. [Extração](extraction-reference-20261219.json) com 4.254 entradas, 4.235 caminhos ext4 presentes, 19 externos e 25 de 27 hashes finais coincidentes. |
| Pré-compilados | [Calculadora e Relógio](lineage-apps-20261219.json) extraídos de product.img e conferidos. Testes do importador e da saída simulada passaram. O AVD já tinha com.android.deskclock. Só a Calculadora foi instalada, aberta pelo Launcher e testada com 3 + 4 = 7. |

### Android virtual

Android SDK x86_64, API 35, AE3A.240806.019/12368160, 720 × 1600 a 280 dpi, SwiftShader, aceleração de CPU desativada e SELinux Enforcing. Ensaio interativo via ADB em AVD descartável. Não foi uma execução integral do script preview-lab.sh. Não há kernel, modem ou drivers Motorola nesse perfil.

O watchdog reiniciou o processo de sistema antes da instalação dos APKs. Ocorreram ANRs de serviços Android e da interface do sistema. A rodada reprova o requisito de estabilidade. Um segundo AVD foi encerrado sem completar o ensaio. O comando snapshot da CLI funcionou, e o analisador de quadros processou dados do Launcher. Esses tempos não caracterizam o aparelho.

O assistente com.android.sdksetup ainda resolvia HOME após sys.boot_completed. A automação agora espera user_setup_complete e Launcher3. No primeiro teste o Monitor indicou tela indisponível e o Launcher misturou inglês e português. Os APKs foram recompilados e reinstalados no AVD após as correções.

No novo Launcher, o toque em Início abriu a grade em português com 13 aplicativos. A seleção manual da Calculadora como item de teste levou o contador de Jogos de zero a um. A remoção da biblioteca retornou o contador a zero, preservando o pacote. Durante uma tentativa por coordenadas com o diálogo em movimento, a confirmação de desinstalação chegou a abrir e foi cancelada. Para reproduzir o teste, espere a animação e identifique o controle pelo texto. O teste não mede desempenho de jogos.

Ao selecionar Reign Monitor pela grade, a janela recebeu foco e exibiu 60,0 Hz, restrição térmica, economia de bateria e valores simulados. Uma coleta precoce de quadros falhou por falta de amostras. Com as janelas já visíveis, a CLI processou 25 quadros elegíveis do Launcher recompilado e cinco do Monitor. Todos passaram do prazo de renderização. Não há evidência de fluidez neste ambiente.

Com a opção de atualização periódica ativada, houve nova leitura e outra amostra de 12 quadros. A tecla Início voltou ao ReignLauncher. Depois da restauração, tanto a resolução da HOME quanto o foco apontaram para com.android.launcher3/.uioverrides.QuickstepLauncher. O PID de system_server permaneceu 1768 entre a instalação e o retorno. Não foram encontrados eventos de ANR ou crash dos pacotes ReignOS ou da Calculadora no buffer consultado ao final. Isso não anula os erros do Android. Ambos os emuladores foram encerrados. Não houve acesso ao celular.

As capturas separadas da entrega são PNGs originais do AVD. O número de aplicativos mudou de 13 para 14 enquanto o sistema concluía a configuração. As telas registram momentos diferentes e horários do Android virtual.

## Histórico de execuções públicas

Rodadas do repositório público taldoshawn/ReignOS. Os números das execuções remetem aos respectivos logs. Os AVDs de teste são emuladores genéricos do Android SDK. Não houve conexão ao telefone do usuário.

| Camada | Evidência | Limite |
|---|---|---|
| Ambiente | Cloud x86_64, cgroup de 2 CPUs e 8 GiB, 7,5 GiB de disco livre no início, sem /dev/kvm. | Capacidade insuficiente para a plataforma integral. |
| Manifesto | repo v2.75 em diretório novo, 1.246 projetos na composição e sete projetos no sync mínimo. HEADs e patches conferidos. [50579017665](https://github.com/taldoshawn/ReignOS/actions/runs/50579017665) passou para referências críticas. | Não foram baixados 1.246 projetos. |
| Patches | Aplicação e reversão de quatro patches em cópias locais das duas árvores fixadas, git diff limpo ao final. | Não valida Soong nem empacotamento. |
| Componentes | [50632714222](https://github.com/taldoshawn/ReignOS/actions/runs/50632714222) passou em b817000. Host com 18 testes Python, 9 Rust, clippy, fmt, verificação de CLI e 20 asserções Java. | Não cobre todos os cenários de uso. |
| APKs | Build Tools 35.0.0, javac 17, min 29, target 35, apksigner v3 e zipalign. APKs e CLI baixados da CI e conferidos com SHA256SUMS. | Chaves efêmeras distintas. Não atualizar uma instalação existente. |
| Rust | Compilação Linux x86_64, Android ARM64 e Android x86_64. Binário ARM64 de b817000 igual no host e CI, SHA-256 b6d79872c27d02894c02de6a7a342f61f5179090839e803a8c372c34e9e45417. | Linux host difere entre ambientes. Sem execução ARM64. |
| Kernel | [Kconfig](https://github.com/taldoshawn/ReignOS/actions/runs/50579019987) e [Image e módulos](https://github.com/taldoshawn/ReignOS/actions/runs/50579333896) passaram. Conferência local do artefato ARM64 de 39.328.256 bytes. A lista ordenada de 60 nomes bate com modules.load. | Módulos não foram carregados. O artefato inclui Module.symvers e lista, sem os arquivos .ko. |
| OTA | [50579676386](https://github.com/taldoshawn/ReignOS/actions/runs/50579676386) passou. Assinatura LineageOS e quatro imagens conferidas no host. | Flags AVB 3 bloqueiam instalação segundo o perfil do projeto. |
| API 35 | [50579429789](https://github.com/taldoshawn/ReignOS/actions/runs/50579429789) passou em 0df5db8. Apps em foco, captura PNG, leitura de memória, CLI x86_64, troca de layout, busca e abertura do Monitor. | Sem drivers Motorola. |
| API 37.2 | [50632715658](https://github.com/taldoshawn/ReignOS/actions/runs/50632715658) abriu ambos, executou snapshot e capturou dados. Na execução local do analisador, 18 quadros elegíveis do Launcher e 14 do Monitor. | A etapa de localizar mode via uiautomator falhou. |

## Falhas investigadas

- [50578979328](https://github.com/taldoshawn/ReignOS/actions/runs/50578979328) — biblioteca libpulse ausente no runner. Instalação explícita em 78858c6.
- [50579130489](https://github.com/taldoshawn/ReignOS/actions/runs/50579130489) — abrir resultado da lista não trouxe o Monitor ao foco. Eventos vinculados a cada item reciclado em 0df5db8 e repetidos com sucesso.
- [50579673409](https://github.com/taldoshawn/ReignOS/actions/runs/50579673409) — screenshot do convidado 37.0 r6 abortou com hasReadColorBufferDma. Captura pela console funcionou, mas a [rodada seguinte](https://github.com/taldoshawn/ReignOS/actions/runs/50579953210) mostrou falha também no mapper.ranchu do emulador ao persistir TaskSnapshot. Mantivemos o registro e passamos ao pacote oficial 37.2 r8.

Para números e metodologia ver [benchmarks](BENCHMARKS.md). Nenhuma rodada atesta aptidão para uso diário.

## Continuação da validação

A [CI em 0a84fec](https://github.com/taldoshawn/ReignOS/actions/runs/50634436953) passou com 19 testes Python, nove Rust e 20 verificações Java. O relatório de kernel em 6f5dbd0 foi exercitado contra a Image, Module.symvers e listas oficiais.

| Android 17 no AVD | Resultado |
|---|---|
| [50633059972](https://github.com/taldoshawn/ReignOS/actions/runs/50633059972) | Monitor e Launcher iniciados. CLI Android analisou 9 e 11 quadros elegíveis nos dois dumps. Launcher ausente ao iniciar o teste de toques após a preparação do compilador. |
| [50633388293](https://github.com/taldoshawn/ReignOS/actions/runs/50633388293) | Mudar a ordem e manter a tela ligada não resolveu o aborto no mapper.ranchu ao persistir a miniatura. |
| [50633664579](https://github.com/taldoshawn/ReignOS/actions/runs/50633664579) | GPU off, lista visível, falha no comando de toque seguinte. |
| [50633946126](https://github.com/taldoshawn/ReignOS/actions/runs/50633946126) | Abrir o Monitor pela pesquisa funcionou, seguido de aborto gráfico no sistema convidado. |
| [50634169586](https://github.com/taldoshawn/ReignOS/actions/runs/50634169586) | HOME real, transição ainda em curso na captura de lista e busca sem texto. |
| [50634437951](https://github.com/taldoshawn/ReignOS/actions/runs/50634437951) | HOME real após espera, foco, lista, busca e abertura passaram. A etapa posterior falhou em hasReadColorBufferDma. Resultado global reprovado. |

Estes testes não medem desempenho físico. O problema afeta o driver virtual inclusive na revisão 37.2. Os resultados de execuções distintas não equivalem a uma rodada integral aprovada. A passagem da API 35 refere-se à revisão 0df5db8.

## Controle e regressão em ff35f07

- [API 37, 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) falhou sem APKs ou Core do ReignOS. Configurações recebeu foco. Ao voltar à HOME do AOSP, system_server recebeu SIGABRT em TaskSnapshotPer. A pilha inclui TaskSnapshotConvertUtil.copyToSwBitmapDirect e GoldfishMapper::readFromHost.
- [API 35, 50638482194](https://github.com/taldoshawn/ReignOS/actions/runs/50638482194) passou com foco, HOME, busca, abertura, snapshot, leitura de frames e PID estável. Launcher e Monitor mostraram PSS de 35.599 e 17.569 KiB. O Core contou 11 e 19 quadros elegíveis, dos quais 9 e 15 ultrapassaram o prazo. Amostra de inicialização sob emulação, sem inferência de eficiência ou fluidez no fogos.
- [CI 50638720404](https://github.com/taldoshawn/ReignOS/actions/runs/50638720404) aprovada em ce6d55f. O passo integrado de ABI exige nova compilação manual. A execução 50635442436 já estava em andamento antes dessa mudança.

## Kernel ARM64 em fea3ae7

[Build 50635442436](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436) aprovado. Artefato [17371312476](https://github.com/taldoshawn/ReignOS/actions/runs/50635442436/artifacts/17371312476) com SHA-256 conferido `c51614c3d6b69309f7307b796267006ac6f829eb4223a810765726e2a643b9af`. Image e Module.symvers idênticos por cmp aos de 50579333896. SHA-256 de Module.symvers `57bca7af75a3a6196e5d96bbd2efd6597dad96be1e6e2b6856938ba2007552eb`. Reproduzir com BUILD.md se o artefato expirar.

Análise local pelo código 5ee005e. Três verificações concluídas com saída 0, 14.237 símbolos exportados e nenhuma divergência detectada. As linhas são verificações separadas com sobreposição de módulos.

| Origem dos módulos | Objetos | Versões de símbolos | Dependências diretas |
|---|---:|---:|---:|
| [Build próprio](abi-50635442436/abi.json) | 60 | 4.292 | 61 |
| [Vendor oficial](abi-50635442436/vendorabi.json) | 60 | 4.292 | 61 |
| [Recovery oficial](abi-50635442436/recoveryabi.json) | 7 | 583 | 1 |

O grafo direto de vendor coincide com o do build próprio. As listas de carga e os índices de dependências da referência foram conferidos. Sem teste de inserção dos módulos, boot, assinatura de produção ou funcionamento físico. [CI de componentes 50639238559](https://github.com/taldoshawn/ReignOS/actions/runs/50639238559) aprovada.

## Execuções anteriores com registros complementares

| Commit | Workflow | Execução | Resultado |
|---|---|---|---|
| 0578de7 | Componentes | [50634168212](https://github.com/taldoshawn/ReignOS/actions/runs/50634168212) | success |
| af24f28 | Componentes | [50633944726](https://github.com/taldoshawn/ReignOS/actions/runs/50633944726) | success |
| 5284e2c | Componentes | [50633663579](https://github.com/taldoshawn/ReignOS/actions/runs/50633663579) | success |
| 2a6e861 | Componentes | [50633387302](https://github.com/taldoshawn/ReignOS/actions/runs/50633387302) | success |
| 6f5dbd0 | Componentes | [50633267800](https://github.com/taldoshawn/ReignOS/actions/runs/50633267800) | success |
| 4be7cc5 | Componentes | [50633058692](https://github.com/taldoshawn/ReignOS/actions/runs/50633058692) | success |
| 5eaa313 | Componentes | [50579953331](https://github.com/taldoshawn/ReignOS/actions/runs/50579953331) | success |
| bd115ac | Componentes | [50579666782](https://github.com/taldoshawn/ReignOS/actions/runs/50579666782) | success |
| 0df5db8 | Componentes | [50579428877](https://github.com/taldoshawn/ReignOS/actions/runs/50579428877) | success |
| 18c6696 | Componentes | [50579327613](https://github.com/taldoshawn/ReignOS/actions/runs/50579327613) | success |
| 78858c6 | Componentes | [50579130483](https://github.com/taldoshawn/ReignOS/actions/runs/50579130483) | success |
| 0087d4e | Componentes | [50579009759](https://github.com/taldoshawn/ReignOS/actions/runs/50579009759) | success |

## Integração posterior

[CI 50639979625](https://github.com/taldoshawn/ReignOS/actions/runs/50639979625) passou em faa3181. [AVD 35 50639803042](https://github.com/taldoshawn/ReignOS/actions/runs/50639803042) passou em bd24c00 com o Core recompilado, verificação dos APKs, foco, lista, busca, abertura e system_server estável. A CLI analisou 21 e 19 quadros. Nenhum teste físico.

[Inventário da OTA](vendor-inventory-20261219.json) conferiu 959 caminhos de vendor com tamanho positivo das listas principais fogos e sm6375-common. As listas atribuem blobs sem pin a fogos_g V1UGS35H.75-14-3-12. A identidade de cada binário em relação ao original Motorola e os direitos de uso não foram estabelecidos. Duas cópias de firmware no ramdisk de boot.img foram comparadas byte a byte com vendor. O módulo do kernel e o arquivo de firmware são objetos distintos.
