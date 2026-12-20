# ReignOS 0.3.0-dev · Prévia 2

O alvo de engenharia é o Moto G34 5G XT2363-1 fogos RETBR com LineageOS 24.0. Esta prévia inclui dois APKs, uma CLI Rust e patches. O ZIP de fontes e os artefatos do laboratório não são OTAs. Use apenas AVD descartável para os APKs. A versão das imagens de teste é independente do alvo Android 17.

## Como experimentar

1. Para reproduzir na nuvem, abra o workflow [Testar APKs e Core no emulador](https://github.com/taldoshawn/ReignOS/actions/workflows/virtual.yml). Escolha a revisão desejada e a API 35, mantendo as duas opções extras desligadas. Os APKs saem no fluxo [Componentes](https://github.com/taldoshawn/ReignOS/actions/workflows/ci.yml). A assinatura temporária muda entre builds.
2. Em um AVD limpo, abra Reign Launcher. A busca fica embaixo. Toque no botão à esquerda para alternar grade e lista. Segure um aplicativo para fixar, ver informações ou classificar como jogo. A busca e a lista sempre incluem os apps do dock.
3. Deslize do relógio para baixo ou toque no botão superior direito para abrir a Central. O volume afeta a mídia. O brilho só vale enquanto essa janela estiver aberta. O sistema controla os rádios. O botão à esquerda do relógio abre ajustes de tema, grade, dock, ícones, movimento e modo minimalista.
4. No Monitor, toque nos cartões para abrir as leituras. O histórico só usa amostras coletadas na sessão. A leitura automática ocorre de cinco em cinco segundos com a tela ativa. A frequência de atualização da tela não mede FPS. A potência estimada da bateria não é uma leitura na tomada.
5. O ensaio da API 35 grava a HOME original, Launcher, filtro Jogos, busca, Monitor, Reign Root, Central e a restauração da HOME. As amostras de `memory/summary.jsonl` incluem a memória proporcional do processo (PSS) e três leituras do sistema. Confira o guia do [Core](CORE.md) para repetir a medição. A abertura por ADB testa o destino de Reign Root e não o Settings modificado.

## O que permanece fora da prévia

| Conjunto | Escopo atual e próxima validação |
|---|---|
| Shell | Launcher, Central e personalização local. A tela de bloqueio, notificações e multitarefa continuam com o Android. |
| Jogos e energia | Biblioteca e diagnóstico de bateria, temperatura e frequência. Faltam perfis por app e ensaios de carga, autonomia e áudio. |
| Segurança | Inspeção de permissões e acesso às configurações de privacidade e rede. Faltam firewall próprio, módulo de elevação e revogação real. |
| Desktop Linux | Exige isolamento e política de arquivos verificáveis. Sem execução ou instalação de ambiente residente. |
| ROM | Falta build integral, confirmação de firmware e vendor, assinatura, recuperação e validação no hardware. Não há canal de OTA própria. |

Para compilar os componentes, siga [BUILD.md](../BUILD.md). Os comandos da [Prévia 1](PREVIEW-1.md) relativos à importação opcional da Calculadora e do Relógio permanecem úteis. Não aplique a série de patches da primeira entrega sobre esta árvore.

## Reign Root · gestão local em desenvolvimento

O Monitor 0.3.0-dev abre a tela Reign Root dentro do próprio pacote. A integração na LineageOS inclui uma entrada em Opções do desenvolvedor. A tela de consulta verifica o usuário principal, o estado das opções e a existência de bloqueio seguro de tela. O aplicativo não solicita DUMP. Android exige essa permissão para outros UIDs abrirem diretamente a atividade, inclusive pelo ADB do emulador.

A tela lista os pacotes com atividade de launcher visíveis ao usuário e preserva os identificadores que têm regras locais. O detalhe de cada pacote informa as contagens de permissões declaradas e marcadas como concedidas pelo PackageManager. Essas contagens não representam acessos privilegiados nem as decisões de AppOps. A tela de aplicativo do Android permite verificar as permissões efetivas.

O usuário pode adicionar um bloqueio local ou retornar à negação padrão. Cada edição pede o modo desenvolvedor sem restrição DISALLOW_DEBUGGING_FEATURES e confirmação pelo Android com a credencial do dispositivo. Se a credencial faltar, o sistema não conseguir confirmar, a tela for recriada ou passarem 60 segundos, a alteração é descartada. O pedido não é recuperado do Intent. Uma decisão não autoriza outra. A regra é indexada pelo nome do pacote no perfil e permanece se esse nome for reinstalado. A tela de histórico mantém até 30 alterações recentes no armazenamento privado do Monitor. A remoção dos dados do Monitor em laboratório descarta as preferências e o histórico.

A política só representa recusas locais, sem backend privilegiado. Nenhuma regra nesta versão é aplicada ao KernelSU ou a módulos externos. A tela não verifica se existe outro mecanismo de root no Android. Não há su próprio, elevação, persistência de autorizações, revogação de sessões em andamento ou administração de módulos. Uma integração no kernel precisará de revisão específica, identidade de aplicativo verificável e controle de acesso independente da interface.

O APK de laboratório passou na inspeção de assinatura v3 e na leitura do manifesto compilado. Os 26 testes de política em Java cobrem negativas, cancelamento, tempo limite, repetição do pedido, restauração e retenção do histórico. Ainda é necessário exercitar autenticação e revogação de regras em AVD descartável com credencial, conferir restrições de perfil e validar a linha de Opções do desenvolvedor em um sistema integrado.

## Reign Root nas Opções do desenvolvedor

O patch `patches/settings-root.patch` modifica o [Settings da revisão fixa do LineageOS 24.0](https://github.com/LineageOS/android_packages_apps_Settings/tree/3e01adbaf64049d4a67ee492739eed8257da0565). A sincronização mínima inclui agora `packages/apps/Settings` entre os oito projetos. O manifesto inclui a nova revisão entre as 317 referências.

A [atualização da revisão anterior](https://github.com/LineageOS/android_packages_apps_Settings/compare/9f6fb1c1bd1d0a586eae0831c59b8539aaf6177c...3e01adbaf64049d4a67ee492739eed8257da0565) muda apenas o estilo e a montagem dos diálogos de configuração de biometria em `SetupFingerprintEnrollFindSensor.java` e `SetupSkipDialog.java`. A árvore Git da nova revisão foi conferida em `1f5389d28362071111b533f470a7f07d32f7efb5`. Mantivemos os 317 caminhos, o patch existente e todas as verificações de revisão.

## Reproduzir a integração

Na raiz do ReignOS, em host de build, com uma pasta Android dedicada e limpa:

```bash
python3 scripts/sources.py check
python3 scripts/check_products.py
bash scripts/sync.sh ../android-check minimal
python3 scripts/integrate.py ../android-check --virtual-only --apply
python3 scripts/integrate.py ../android-check --virtual-only --undo --apply
python3 scripts/integrate.py ../android-check --apply
python3 scripts/integrate.py ../android-check --undo --apply
```

A opção `--virtual-only` inclui o Settings e vendor/lineage. O modo completo de integração também inclui o produto fogos. A sincronização mínima serve para revisar os patches. O build via Soong continua precisando de uma árvore integral. Em árvores com os patches da versão anterior, reverta-os usando o integrador daquela versão antes de sincronizar ou use uma árvore limpa.

## Comportamento e limites

Em uma imagem com Settings modificado, procure **Sistema → Opções do desenvolvedor → Depuração → Gerenciador Reign Root**. A entrada exige o usuário do sistema, administrador, com as opções ativas e a depuração permitida pela política. O controlador confere o componente antes de exibi-lo e ao clicar. Ele aceita exclusivamente `org.reignos.monitor/.RootActivity` protegida por `android.permission.DUMP` na cópia original da imagem. Bloqueia classes alternativas, aliases, apps avulsos, suspensos, desativados e atualizações de sistema instaladas sobre a cópia original. O atalho não concede permissões, não altera o root do ADB e não ativa um mecanismo de elevação.

O AVD comum com APKs instalados por fora não contém esse Settings. Para testar a entrada real, use um Cuttlefish descartável compilado com o patch e o ReignMonitor na partição de produto. Confirme que a entrada some ao desativar as opções, que um perfil secundário não tem acesso e que o toque abre apenas o gerenciador. Essa etapa ainda depende da imagem integral.

## Verificações realizadas no host

- Patches aplicados e revertidos em ambos os modos por `scripts/check_products.py`, com Git apontado para réplicas locais das revisões fixadas. Conferidos o XML da tela, o contrato da atividade protegida e a ausência de alterações após a reversão.
- AAPT2 35 compilou os XMLs da tela e os recursos em inglês e pt-BR. O controlador foi compilado isoladamente com JDK 17, SDK 35, AndroidX e fontes de SettingsLib do framework fixado em `a13cf5bff16adc794aabde96c1855f2851fcbd4f`. Duas anotações internas ausentes do SDK público foram simuladas.
- O bytecode do controlador, executado com serviços Android simulados no host, recusou 20 cenários de bloqueio e mudanças durante o clique. A visibilidade, a resposta a outra chave e a abertura explícita autorizada também passaram. Sem build integral de Settings ou boot da ROM neste teste.

Após a atualização, repetimos os testes acima e verificamos que o controlador e o botão de depuração como root do ADB continuam presentes e independentes do Gerenciador Reign Root. O manifesto do Settings permaneceu idêntico ao da revisão oficial. O pacote ReignMonitor expõe a atividade sem filtro implícito e com a permissão de entrada `android.permission.DUMP`.

## Abertura opcional

O arquivo `scripts/BootAnimation.java` desenha a coroa, o nome, a órbita e os reflexos em Java2D, sem depender de tipografia instalada. O formato contém 42 quadros de entrada e 42 em repetição, 360 × 264, 24 fps, fundo preto e sem áudio. As duas partes são interrompíveis. A repetição não indica progresso. O ZIP com os quadros e o descritor é um recurso do sistema e não é um pacote de instalação.

Na raiz do ReignOS com JDK 17 ou 21, gere em um arquivo novo e valide os testes.

```sh
mkdir -p out
java -Djava.awt.headless=true scripts/BootAnimation.java out/bootanimation.zip
python3 -m unittest discover -s tests -p 'test_boot_animation.py'
```

Em uma árvore integral de laboratório já preparada, selecione a animação com `REIGN_BOOT_ANIMATION=1 bash vendor/reign/scripts/build-product.sh virtual`. A opção também vale para o alvo de engenharia fogos quando todos os insumos estiverem disponíveis. Por padrão, a árvore mantém a animação da base. O script passa o caminho pelo parâmetro TARGET_BOOTANIMATION usado em `vendor/lineage/config/BoardConfigSoong.mk`. Antes do empacotamento final exige igualdade byte a byte com `product/media/bootanimation.zip` e confere o hash da entrada.

A verificação local cobriu o arquivo gerado e um produto simulado, inclusive a rejeição de conteúdo alterado. A cópia pela regra Soong, a reprodução na inicialização do Android, os recursos gráficos usados e o encerramento da animação em hardware ainda precisam de validação. A prévia em vídeo reproduz apenas os quadros do gerador, centralizados em 720 × 1600.
