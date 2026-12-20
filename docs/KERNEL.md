# Reign Kernel

Base [motorola/sm6375](https://github.com/LineageOS/android_kernel_motorola_sm6375/tree/d38029118fc8af277fd95b6ad0b3c98609fc85e0) Linux 5.4.302, alvo holi ARM64. A verificação de fontes compara 15 entradas dos repositórios com os SHA-256 de kernel/inputs.sha256.json. Distingue a lista de boot normal (60 nomes) e a de recovery (7). Um nome na lista não prova que o módulo carrega.

A configuração passa por vendor/holi-qgki_defconfig, vendor/ext_config/lineage_moto-holi.config e vendor/ext_config/moto-holi-fogos.config. O fragmento [reign-fogos.config](../kernel/reign-fogos.config) exige SELinux, PSI e CFI sem modo permissivo e restringe leitura de logs do kernel a usuários autorizados. Ao comparar a configuração original com a resolvida, só SECURITY_DMESG_RESTRICT muda de n para y. Verificar impacto em ferramentas de diagnóstico no laboratório.

O resultado local inclui WALT, schedutil, CPUFreq, CPUIdle, cgroups, freezer, MEMCG, PSI, ZSMALLOC, ZRAM como módulo, F2FS, ext4, TSENS, dm-verity, LTO e CFI. Suporte compilado não garante ativação nem ganho de desempenho. USER_NS, PID_NS, SYSVIPC, CGROUP_PIDS e VIRTUALIZATION estão desativados. Não habilitamos namespaces por conveniência. O isolamento de um Debian completo precisa de modelo de ameaça, compatibilidade com SELinux, armazenamento privado, ciclo de vida e testes de fuga e encerramento antes de liberar o Desktop. Não existe daemon de desktop.

## Privilégios

A [documentação do KernelSU Next](https://github.com/KernelSU-Next/KernelSU-Next/blob/637c18ba359ea6e63bb7d32e1876853513dc447c/docs/README.md) inclui Linux 5.4 com driver embutido. O [perfil UAPI v4](https://github.com/KernelSU-Next/KernelSU-Next/blob/637c18ba359ea6e63bb7d32e1876853513dc447c/uapi/app_profile.h) expõe identidade, UID, allow_su e perfil. Isso não comprova autenticação biométrica, concessão temporária ou revogação global imediata no fogos. KernelSU Next não foi incorporado. O validador rejeita CONFIG_KSU ativo. Uma versão futura precisa bloquear novas concessões ao desativar, registrar a decisão e esclarecer que processos já privilegiados podem conservar credenciais até serem encerrados. Exigir perfil opt-in, autenticação local, teste de expiração e recuperação sem módulos. Não incorporar mecanismos de ocultação.

## Ensaios

Use o workflow manual de kernel ou os comandos abaixo em Linux x86_64 com Clang, LLVM, LLD, make, bison, flex, m4, libelf-dev, libssl-dev, Python 3 e bc. Use uma árvore limpa e confiável. Kbuild executa código do checkout. A validação parcial de arquivos não autentica todos os arquivos da árvore.

```sh
python3 scripts/kernel.py --fetch
bash kernel/configure.sh /caminho/kernel/motorola/sm6375 /caminho/saida-nova
bash kernel/build.sh /caminho/kernel/motorola/sm6375 /caminho/saida-nova image
```

Sem o último argumento, o ensaio limita-se a objetos de PSI, ZRAM e F2FS. O modo image solicita Image e modules. Ainda faltam a cadeia de compilação específica da plataforma, validação de todas as dependências, símbolos, módulos de fornecedor, DTB/DTBO, ramdisks, assinatura e boot. Nenhum resultado desse ensaio é uma imagem boot ou OTA.

## Artefato experimental

A [execução em 18c6696](https://github.com/taldoshawn/ReignOS/actions/runs/50579333896) concluiu a compilação Image e modules. A Image descompactada é ARM64 little-endian com páginas de 4 KiB e versão 5.4.302-moto-gd38029118fc8. SHA-256 db3e16df0260956391ee987b5205f33a709414fce345b28cec27ddbbde13a9d1. A compilação independente não atesta compatibilidade com módulos de uma nightly existente. O ensaio preserva a lista compilada e Module.symvers. A próxima compilação de integração precisa dos próprios módulos, verificação de ABI e integração com ramdisk e vendor.

Com o artefato extraído em out/ker e o sync mínimo concluído, execute `python3 scripts/kernel_report.py out/ker ../android-check/device/motorola/fogos`. A ferramenta confere os hashes das duas listas oficiais, nomes, formato do cabeçalho e estrutura de Module.symvers. A execução inicial retornou 60 módulos, sete de recovery, 14.237 símbolos exportados e CRC de module_layout 0x46c76767. Isso não autentica o arquivo nem verifica as dependências internas de cada .ko.

## Verificação de vendor

O [procedimento atual](../BUILD.md) compara ELF, versões e grafo do vendor autenticado com o kernel de laboratório sem carregar módulos. Sete nomes constam simultaneamente nas listas de carga e bloqueio. Na árvore fogos fixada, init/init.mmi.overlay.rc contém carga explícita dos dois módulos de carga elétrica e dos dois de toque. init/init.oem.fingerprint2.sh referencia Goodix e FPC. O script rootdir/bin/init.oem.hw.sh de sm6375-common contém insmod para utags. Os três arquivos correspondem byte a byte aos do vendor autenticado. Verificar o comportamento efetivo em laboratório. Preservar a lista original. A referência inclui ainda softdep machine_dlkm pre: bt_fm_slim, fora do grafo de importações fortes.
