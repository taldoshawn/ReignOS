# Decisões

1. Priorizar APKs e CLI independentes devido à capacidade medida. Preservar os alvos da LineageOS reduz divergências de produto. A configuração Cuttlefish permite trabalhar sem blobs Motorola.
2. Verificar e extrair a OTA sem remontar partições. Qualquer substituição invalida a assinatura original. Permissões, capabilities, contextos, atributos, árvores de integridade e tamanhos de grupo precisam ser reconstruídos com as ferramentas da plataforma.
3. Manter root ausente, launcher de fallback, limites térmicos e gerenciamento Android. Não há evidência física para ajustar ZRAM, LMKD, carregamento ou codecs.
4. Não distribuir o Updater original numa árvore modificada. Um canal próprio exige chaves independentes, proteção de rollback e testes de recuperação. O teste de referência documenta flags inseguras sem aceitá-las para lançamento.
5. Não há processo permanente para monitoramento. Se IPC privilegiado vier a ser necessário, avaliar AIDL com controle de identidade do chamador, domínio SELinux dedicado e medição de custo antes da integração.
6. Preservar metadados de módulos antes de verificar a ABI para permitir diagnóstico após uma reprovação. Manter módulos e partições oficiais fora dos artefatos compartilhados. Inspecionar a referência autenticada em memória e comparar sua política de carga com as árvores fixadas.
7. Separar o controle AOSP da regressão dos componentes. Um aborto do sistema invalida a rodada mesmo se o foco do aplicativo tiver sido confirmado. Preservar o teste de miniaturas e as proteções do sistema.
8. Aproveitar Calculadora e Relógio pré-compilados apenas por importação local verificada. Manter a opção de compilação da base. Não reutilizar partições assinadas em um produto modificado.
9. Manter a biblioteca de jogos local e permitir correção manual por atividade. Mostrar as leituras públicas do Android sem alterar limites térmicos ou forçar frequência.
