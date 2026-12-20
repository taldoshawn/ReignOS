# Roadmap

| Fase | Evidência e próxima condição |
|---|---|
| 0 · Investigação | Acesso, manifests, sync mínimo e Actions verificados. Confirmar licenças do conjunto de blobs e capacidade para a árvore completa. |
| 1 · Foundation | APKs, CLI e kernel compilados separadamente. Faltam Soong integrado, módulos empacotados, DTBO, boot e AVB validado. |
| 2 · Preview | Prévia 2 com Launcher, Central de controle, Monitor, gerenciador local e medição de memória em Rust. O fluxo de oito estados passou na API 35 em [50657275949](https://github.com/taldoshawn/ReignOS/actions/runs/50657275949). Prévia 1 de fontes com biblioteca de jogos, Monitor e integração opcional de APKs. Rodada em KVM com busca e restauração da HOME aprovada após corrigir a espera pela interface. Controle AOSP da API 37 bloqueado. A [abertura vetorial](docs/ABERTURA.md) tem dois alvos, virtual e fogos. Conferir o início e a interrupção no boot integrado. Expandir testes de atualização de apps, acessibilidade, gestos e regressão de memória. |
| 3 · Alpha | Exigir build Cuttlefish, target_files, assinaturas dedicadas, recuperação e testes de imagem antes do laboratório físico. Validar a entrada de Settings numa imagem integrada. Backend de root ainda ausente. |
| 4 · Beta | Validar hardware e OTA. Comparar LMKD, ZRAM e desempenho. Avaliar Desktop isolado, Engine, privacidade, Shell, Settings e administração explícita. |
| 5 · 1.0 | Exigir testes prolongados, revisão de segurança, regressão, continuidade de chaves e restauração comprovada. Sem data de lançamento. |

Checklist físico pendente em aparelho reserva — boot, reinicialização, tela, toque, brilho, biometria, sensores, GPS, câmeras, áudio, microfone, Bluetooth, Wi-Fi, SIM, chamadas, dados, 4G, 5G, USB, OTG, carga, suspensão, autonomia, GPU, temperatura, criptografia, SELinux, notificações, atualização e recuperação. Registrar a evidência de cada item antes de recomendar uso diário.
