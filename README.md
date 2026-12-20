# ReignOS
**Your device. Your rules.**

[![Coroa ReignOS em movimento](docs/ReignOS-Coroa.gif)](docs/ABERTURA.md)

[Ver a abertura em vídeo](https://raw.githubusercontent.com/taldoshawn/ReignOS/main/docs/ReignOS-Abertura-2.mp4) · [Galeria do emulador](docs/GALERIA.md) · [Como gerar e conferir a animação](docs/ABERTURA.md)

**Prévia 2 · 0.3.0-dev** · [Interface, administração e memória](docs/PREVIEW-2.md) · [Guia de fontes, compilação e componentes opcionais](docs/PREVIEW-1.md) · [Evidências](docs/TEST_RESULTS.md)

Distribuição Android experimental baseada na LineageOS 24.0 para Motorola Moto G34 5G (fogos), com componentes também testáveis em AVD. A prioridade é proteger dados e manter compatibilidade antes de otimizar memória.

**Não instale no aparelho principal.** Não há ROM ReignOS instalável, OTA própria, validação física ou promessa de migração sem formatação. A Image de kernel não é boot.img.

| Disponível | Como conferir |
|---|---|
| Reign Launcher e Monitor | [Testes em emulador](https://github.com/taldoshawn/ReignOS/actions/workflows/virtual.yml) |
| CLI Rust e APKs experimentais | [Componentes](https://github.com/taldoshawn/ReignOS/actions/workflows/ci.yml) |
| Kernel ARM64 e inventário de módulos | [Build de laboratório](https://github.com/taldoshawn/ReignOS/actions/runs/50579333896) |
| Verificação de origem, payload e política AVB | [Relatório da referência](docs/OTA.md) |

Consulte [estado](PROJECT_STATE.md), [resultados](docs/TEST_RESULTS.md), [build na nuvem](docs/BUILD.md), [arquitetura](docs/ARCHITECTURE.md), [aparelho](docs/DEVICE_FOGOS.md), [recuperação](docs/RECOVERY.md) e [roadmap](ROADMAP.md).

Código original sob Apache-2.0 salvo indicação específica. Fragmento de kernel GPL-2.0-only. Os componentes externos mantêm suas licenças. Nenhum blob de fornecedor é distribuído neste Git.

[Retomar](HANDOFF.md) · [Progresso](PROGRESS.md) · [Fila](TASKS.md) · [Build](BUILD.md) · [Decisões](DECISIONS.md) · [Problemas conhecidos](KNOWN_ISSUES.md)
