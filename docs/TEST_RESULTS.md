# Evidências de validação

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
