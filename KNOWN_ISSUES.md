# Bloqueios conhecidos

## Prévia 2

- Na tela inicial Reign, as medianas foram 2,803 GB disponíveis, 1,200 GB livres e 1,308 GB indisponíveis. Nenhuma das 24 leituras chegou ao limite de 1 GB indisponível. Ainda falta comparar com a LineageOS em repouso e sob uso real no mesmo hardware.
- Dos quadros HWUI com prazo, 15/15 do Launcher e 7/7 do Monitor terminaram atrasados. A amostra curta de abertura com renderização por software não comprova fluidez no aparelho. Na primeira rodada houve corte da barra de status inclusive no Launcher3. Na nova captura a barra apareceu completa. Validar densidade, recortes e rotação em outros perfis.
- A Central pertence ao Launcher. O controle de brilho afeta só a janela. A integração no Settings é um patch testado isoladamente. O Reign Root edita recusas locais e não concede nem revoga privilégios de sistema. A confirmação do Android passou no AVD em [50661994129](https://github.com/taldoshawn/ReignOS/actions/runs/50661994129). Ainda falta testar a entrada pelo Settings integrado e as restrições de perfil.

## Histórico e demais restrições

- Prévia 1 em AVD 35 sem KVM com reinício de system_server antes da instalação e aplicativos do sistema sem resposta, inclusive System UI. A segunda instância foi encerrada sem fluxo completo. O fluxo com KVM passou na API 35 após as correções. Isso não explica todas as falhas locais sem aceleração nem valida a API 37. A imagem 37 continua bloqueada pelos resultados anteriores.
- A referência de 19/12 usa SHA256_RSA2048 em vbmeta_system. Dois hashes finais de Wi-Fi Display divergiram das listas de extração. Inspecionar o material original e os ajustes upstream, sem substituir os hashes só para aprovar a conferência.
- Sem build integral, vendor licenciado completo, cadeia própria de assinatura, boot, migração ou recuperação testados. A referência de 19/12 tem flags AVB 3. Nenhum canal de atualização ativo.
- O kernel avulso ainda não compõe boot.img com módulos, DTBO e vendor_boot compatíveis. Não reutilize módulos de outra compilação.
- Emulador 37.0 r6 falhou na leitura do buffer gráfico. A imagem 37.2 r8 abriu os apps. Automação por coordenadas depende do Pixel 6 de resolução fixa. Os emuladores não representam modem, energia, sensores ou GPU do aparelho.
- O Monitor não mede potência da tomada. A CLI pode reportar métricas ausentes sob SELinux. O desktop nativo depende de isolamento não disponível na configuração atual.
- Launcher limitado ao usuário atual e apps visíveis ao PackageManager. Perfis de trabalho, acessibilidade completa, sessões longas, multitarefa e troca da HOME padrão em hardware real não foram validados. Os APKs são de teste e não têm chave de atualização persistente.
- Cada execução pública tem retenção curta. Se expirar, reproduzir pela revisão. Imagens upstream rotativas podem sair do catálogo e exigir nova análise. A configuração do runner e o SDK Manager mudam independentemente dos pins.

Atualização em 0a84fec — o AVD 37.2 r8 também pode abortar no mapper.ranchu ao salvar uma miniatura de tarefa. A troca de HOME foi exercitada apenas em AVD. A próxima investigação deve isolar esse defeito com duas atividades padrão do sistema e uma imagem ou versão de emulator diferente, antes de atribuir a causa aos aplicativos. Não excluir verificações de foco ou aceitar o aborto como sucesso.

Na [execução 50635655500](https://github.com/taldoshawn/ReignOS/actions/runs/50635655500), desativar GLDMA e GLDMA2 não eliminou o aborto em TaskSnapshotConvertUtil. O [código de referência gfxstream](https://android.googlesource.com/platform/hardware/google/gfxstream/+/d047a57228332d995d36600792fa9ccc26cf8ae6/host/RenderControl.cpp#496) trata a leitura de color buffer separadamente, condicionada a GlDirectMem e HasSharedSlotsHostMemoryAllocator. Testar a desativação da segunda opção exclusivamente no emulador. Essa revisão de referência não autentica a versão exata do binário do SDK.

A [rodada 50636730495](https://github.com/taldoshawn/ReignOS/actions/runs/50636730495) reproduziu a mesma falha de TaskSnapshot no host 36.5.11 e ainda houve abortos de porta serial. Descartada a troca isolada do host. [CI 50636728481](https://github.com/taldoshawn/ReignOS/actions/runs/50636728481) aprovada. Testar outra imagem oficial 37.0 r8 Google APIs apenas no AVD, sem incluir GApps no produto.

O runner de [50637133963](https://github.com/taldoshawn/ReignOS/actions/runs/50637133963) informou Pkg.Revision=7 em source.properties para a variante Google APIs 37.0, diferente do catálogo. A execução parou antes do boot. A [CI 50637132808](https://github.com/taldoshawn/ReignOS/actions/runs/50637132808) passou. A conferência local passa a usar o número informado pela imagem instalada.

O teste Google APIs [50637679436](https://github.com/taldoshawn/ReignOS/actions/runs/50637679436) confirmou 4,9 GiB livres, mas o serviço de instalação retornou Broken pipe. [CI 50637677558](https://github.com/taldoshawn/ReignOS/actions/runs/50637677558) aprovada. O fluxo padrão volta ao AOSP e permite comparar opcionalmente o host 37.4.4 do [arquivo Android](https://developer.android.com/studio/emulator_archive) com SHA-256 fixado.

Host 37.4.4 [50638083878](https://github.com/taldoshawn/ReignOS/actions/runs/50638083878) também abortou em mapper.ranchu após a busca. CI [50638082890](https://github.com/taldoshawn/ReignOS/actions/runs/50638082890) passou. Para isolar a falha sem APKs ou Core, execute gh workflow run virtual.yml -f api=37 -f control=true. Esse modo abre Configurações e volta à HOME padrão, verificando PID e log de crash.

O [controle AOSP 50638477652](https://github.com/taldoshawn/ReignOS/actions/runs/50638477652) confirmou o mesmo SIGABRT sem instalar ReignOS. O defeito independe dos aplicativos nesse ambiente. Não repetir a matriz anterior. Exigir controle estável em ambiente corrigido e depois repetir o fluxo completo da API 37. A aprovação da API 35 cobre somente a regressão de componentes.
