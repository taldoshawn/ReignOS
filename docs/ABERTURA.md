# Abertura ReignOS

[![Coroa ReignOS](ReignOS-Coroa.gif)](ReignOS-Abertura-2.mp4)

[MP4 em 720 × 1600](https://raw.githubusercontent.com/taldoshawn/ReignOS/main/docs/ReignOS-Abertura-2.mp4) · [Galeria de aplicativos](GALERIA.md) · [Código vetorial](../scripts/BootAnimation.java)

O traço acompanha a borda da coroa. As dobras se abrem, o símbolo sobe e as sete letras aparecem em sequência. Um reflexo sobre a base se move enquanto o Android carrega. Não há indicador de porcentagem nem tempo mínimo de espera.

O vídeo usa os PNGs extraídos do ZIP com os deslocamentos originais, em tamanho nativo sobre fundo preto. Mostra a introdução e duas repetições, por 6,6 segundos. O GIF mostra um recorte central com uma repetição e volta ao início. Nenhum dos dois mede o tempo de partida do telefone.

## Gerar o recurso

Na raiz deste projeto com JDK 17 ou 21, use um caminho novo para a saída.

```bash
mkdir -p out
dest=$(mktemp -d out/abertura.XXXXXXXX)
java -Xmx256m -Djava.awt.headless=true scripts/BootAnimation.java "$dest/bootanimation.zip"
unzip -tq "$dest/bootanimation.zip"
sha256sum "$dest/bootanimation.zip"
python3 -m unittest discover -s tests -p 'test_boot_animation.py'
python3 -m unittest discover -s tests -p 'test_build_product.py'
```

O ZIP contém apenas o recurso de animação. Não é uma atualização, uma imagem de boot ou um instalador. A cópia gerada no JDK 17 do laboratório tem 3.047.902 bytes e SHA-256 `a9821c9e74e9da6548c1269c0185508d7b2f0237511bf95c09658218900c63ba`. Diferenças entre bibliotecas gráficas do host podem mudar os bytes. A validação do produto usa o hash da própria compilação.

| Parte | Quadros | Duração a 30 fps | Reprodução |
|---|---:|---:|---|
| part0 | 90 | 3 s | Uma vez |
| part1 | 54 | 1,8 s | Até o encerramento pelo Android |

Os dois trechos usam o tipo interrompível `p` do [formato Android](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/cmds/bootanimation/FORMAT.md). A área lógica mede 432 × 352. Os PNGs RGB são recortados e reposicionados por `trim.txt`. A repetição soma 3.650.400 pixels contra 3.991.680 da anterior, cerca de 8,5% a menos. Essa conta descreve o conteúdo dos quadros. O uso de RAM e de memória gráfica precisa de medição no sistema.

## Conferir no AVD

No [fluxo virtual](https://github.com/taldoshawn/ReignOS/actions/workflows/virtual.yml), selecione API 35 e deixe as duas caixas desmarcadas. Após restaurar a tela inicial original e concluir as oito medições, o script compila um [aplicativo de teste](../scripts/BootPreview.java) sem permissões, verifica o ZIP dentro do APK e o instala no AVD descartável. O aplicativo lê 144 PNGs e apresenta dois ciclos depois da entrada. O teste grava `BootPreview.png` no quadro 90, remove o aplicativo e volta ao Launcher3. Os arquivos do artefato ficam disponíveis por três dias.

Esse reprodutor carrega as imagens em memória para inspecionar o conteúdo. Nenhuma parte dele entra no produto Android. A reprodução em aplicativo não valida o processo nativo de inicialização.

[Ver a captura original no Android 15](ReignOS-AVD-Abertura.png)

O AVD 35 [50661994129](https://github.com/taldoshawn/ReignOS/actions/runs/50661994129) executou o código de [0ab2402](https://github.com/taldoshawn/ReignOS/commit/0ab240220018b25cdb15adfbb7e23aa8338d7f52). O teste de reprodução decodificou os 144 PNGs do ZIP em um app descartável. A comparação de 152.064 pixels RGB no quadro 90 não encontrou diferenças. A captura mostra o aplicativo de teste depois da inicialização do AOSP. A partida da imagem integrada continua pendente.

## Comparar a captura com o quadro do ZIP

Extraia o artefato do AVD em uma pasta nova, sem misturar execuções. Na raiz do repositório, indique a pasta em `evidence` e rode o verificador com JDK 17 ou 21.

```bash
java -Djava.awt.headless=true scripts/BootFrameCheck.java "$evidence/bootanimation.zip" "$evidence/BootPreview.png"
python3 scripts/avd_report.py "$evidence"
```

O [verificador](../scripts/BootFrameCheck.java) lê a posição do primeiro PNG de part1, recompõe o fundo preto e compara os 152.064 pixels RGB da área central sem redimensionar. Rejeita imagem vazia e qualquer diferença. As barras de sistema ficam fora da região de comparação. Esse teste cobre o quadro final escolhido. Ele não mede os intervalos entre quadros.

## Validar a integração

Na árvore integral preparada conforme o [guia de compilação](../BUILD.md), execute `bash vendor/reign/scripts/build-product.sh virtual`. Para escolher a animação da LineageOS, use `REIGN_BOOT_ANIMATION=0 bash vendor/reign/scripts/build-product.sh virtual`. O padrão ReignOS também vale para fogos quando seus pré-requisitos forem satisfeitos.

O script define `TARGET_BOOTANIMATION`, confere o SHA-256 e compara byte a byte o ZIP de entrada com `product/media/bootanimation.zip` e `PRODUCT/media/bootanimation.zip` de target_files. O link relativo do modo escuro deve apontar para o mesmo arquivo. Uma árvore simulada cobre falhas de integridade, duplicatas e links ausentes. Ainda é necessário conferir Soong, a animação nativa, a transição para a tela de bloqueio e o consumo gráfico em uma imagem integrada.
