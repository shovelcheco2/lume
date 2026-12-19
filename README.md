# Lume

[English](README.en.md)

<p align="center">
  <img src="fastlane/metadata/android/pt-BR/images/icon.png" alt="Ícone do Lume" width="128" height="128">
</p>

<p align="center"><b>Galeria de fotos para Android com o visual do iOS 26 e o comportamento do Android.</b></p>

<p align="center">
  <a href="https://github.com/shovelcheco2/lume/releases/latest"><img alt="Versão" src="https://img.shields.io/github/v/release/shovelcheco2/lume?label=vers%C3%A3o"></a>
  <a href="https://github.com/shovelcheco2/lume/actions/workflows/build.yml"><img alt="CI" src="https://img.shields.io/github/actions/workflow/status/shovelcheco2/lume/build.yml?label=CI"></a>
  <a href="#licença"><img alt="Licença" src="https://img.shields.io/github/license/shovelcheco2/lume"></a>
  <a href="#requisitos"><img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white"></a>
</p>

<p align="center">
  <a href="https://github.com/shovelcheco2/lume/releases/latest"><img alt="Baixar no GitHub Releases" src="https://img.shields.io/badge/Baixar-GitHub%20Releases-181717?style=for-the-badge&logo=github"></a>
  <a href="obtainium://add/https://github.com/shovelcheco2/lume"><img alt="Obter no Obtainium" src="https://img.shields.io/badge/Obter%20no-Obtainium-6750A4?style=for-the-badge"></a>
</p>

O Lume lê as fotos e vídeos do próprio aparelho e os mostra com vidro líquido, molas e tipografia Inter, inspirado no
app de fotos do iOS. Tudo é processado no aparelho: sem conta, sem servidor, sem nuvem.

## Capturas de tela

| Fototeca | Visualizador | Coleções | Memórias |
| --- | --- | --- | --- |
| ![Fototeca](fastlane/metadata/android/pt-BR/images/phoneScreenshots/1_fototeca_claro.jpg) | ![Visualizador](fastlane/metadata/android/pt-BR/images/phoneScreenshots/2_visualizador_claro.jpg) | ![Coleções](fastlane/metadata/android/pt-BR/images/phoneScreenshots/3_colecoes_claro.jpg) | ![Memórias](fastlane/metadata/android/pt-BR/images/phoneScreenshots/4_memorias_claro.jpg) |
| ![Fototeca, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/1_fototeca_escuro.jpg) | ![Visualizador, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/2_visualizador_escuro.jpg) | ![Coleções, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/3_colecoes_escuro.jpg) | ![Memórias, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/4_memorias_escuro.jpg) |

| Busca | Editor | Mapa | Pessoas |
| --- | --- | --- | --- |
| ![Busca](fastlane/metadata/android/pt-BR/images/phoneScreenshots/5_busca_claro.jpg) | ![Editor](fastlane/metadata/android/pt-BR/images/phoneScreenshots/6_editor_claro.jpg) | ![Mapa](fastlane/metadata/android/pt-BR/images/phoneScreenshots/7_mapa_claro.jpg) | ![Pessoas](fastlane/metadata/android/pt-BR/images/phoneScreenshots/8_pessoas_claro.jpg) |
| ![Busca, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/5_busca_escuro.jpg) | ![Editor, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/6_editor_escuro.jpg) | ![Mapa, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/7_mapa_escuro.jpg) | ![Pessoas, escuro](fastlane/metadata/android/pt-BR/images/phoneScreenshots/8_pessoas_escuro.jpg) |

As imagens de demonstração usam só mídia livre; ver [Créditos](#mídia-das-capturas).

## Recursos

### Fototeca

- Grade por dia, mês e ano, com pinça para mudar a densidade
- Seleção em lote e filtros
- Mais recente embaixo, como no iOS
- Opção para ocultar as fotos e vídeos do WhatsApp, sem apagar nada

### Visualizador

- Zoom, vídeo, Live Photos, GIF animado e fotos HDR
- Painel de informações com data, câmera, arquivo, lugar e rostos
- Definir como papel de parede (tela inicial, bloqueio ou ambas)

### Coleções

- Álbuns, Dias, Meses, Anos, Favoritos e Recentes
- Tipos de mídia: vídeos, selfies, capturas de tela, Live Photos, panoramas e outros
- Em Nenhum Álbum

### Memórias e apresentação

- Memórias geradas por data e lugar
- Apresentação de slides com música; os vídeos tocam até o fim

### Busca

- Por texto, data, lugar e tipo
- Por conteúdo (rótulos de imagem) e por OCR, o texto dentro das fotos

### Pessoas

- Reconhecimento de rostos no aparelho, agrupamento, nomes e fusão de pessoas

### Duplicatas

- Detecção de fotos idênticas e semelhantes, com mesclagem

### Mapa

- Fotos com localização num mapa, com nomes de lugares que funcionam offline

### Ocultos e Apagados

- Itens Ocultos protegidos por biometria ou pela credencial do aparelho
- Apagados com prazo para recuperar

### Editor

- Ajustes de cor e luz, filtros, recorte, giro, endireitar e perspectiva
- Live Photos (quadro-chave, mudo)
- Marcação com desenho e texto
- Edição de vídeo: corte e mudo

### Integrações com o Android

- Seletor de fotos para outros apps (`GET_CONTENT` e `PICK`)
- Abrir com: imagens e vídeos de outros apps abrem no Lume
- Atalhos no ícone: Buscar, Favoritos, Recentes e Memórias
- Widget "Fotos em Destaque" com uma memória ou uma foto
- Tema claro e escuro, ícone monocromático
- Idiomas: português e inglês, conforme o idioma do aparelho

## Privacidade

Fotos, vídeos, rostos, texto reconhecido e índices ficam no aparelho. Nada é enviado, não há conta, não há
servidor do Lume, nem análise de uso ou publicidade.

A rede é usada em dois casos:

- **Mapa:** os tiles e estilos vêm do [OpenFreeMap](https://openfreemap.org). O servidor recebe os pedidos de tiles
  da região vista no mapa; nenhuma foto, nome de arquivo ou coordenada de foto é enviada.
- **Modelos do ML Kit:** o Google Play services baixa no aparelho os modelos de OCR, rótulos de imagem e detecção de
  rostos. O processamento depois é local.

O modelo de reconhecimento de rostos (MobileFaceNet) e os nomes de lugares vão embutidos no app. Sem internet, tudo
funciona, exceto o fundo do mapa e o primeiro download dos modelos do ML Kit.

### Permissões

| Permissão | Para que serve |
| --- | --- |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` | Ler as fotos e os vídeos do aparelho |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Funcionar com acesso parcial, só às mídias que você escolher |
| `ACCESS_MEDIA_LOCATION` | Ler o local gravado nas fotos (mapa, lugares, busca por lugar) |
| `SET_WALLPAPER` | Definir uma foto como papel de parede |
| `USE_BIOMETRIC` | Proteger Ocultos e Apagados com biometria ou credencial do aparelho |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Carregar o mapa (OpenFreeMap) e deixar o Google Play services baixar os modelos |
| `WAKE_LOCK`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED` | Tarefas em segundo plano, como indexar e editar vídeo (vêm das bibliotecas WorkManager e Media3) |

O Lume não pede a localização do aparelho: as permissões `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION`,
adicionadas pela biblioteca do mapa, são removidas do manifesto.

## Requisitos

- Android 14 (API 34) ou superior.
- Aparelho arm64; o release inclui só `arm64-v8a`.
- Google Play services, para busca por conteúdo, OCR e rostos (ML Kit).

## Instalação

### GitHub Releases

1. Baixe o APK `lume-v<versão>.apk` em [Releases](https://github.com/shovelcheco2/lume/releases/latest).
2. Abra o arquivo e permita a instalação de apps do navegador ou gerenciador de arquivos, se o Android pedir.
3. Confira o certificado (abaixo) antes de abrir.

### Obtainium

Com o [Obtainium](https://obtainium.imranr.dev/) você instala e recebe as atualizações direto do GitHub:

1. Instale o Obtainium.
2. Toque em [este link](obtainium://add/https://github.com/shovelcheco2/lume), ou em **Adicionar app** e cole
   `https://github.com/shovelcheco2/lume`.
3. Toque em **Instalar**.

### Impressão digital do certificado

Os releases são assinados com a mesma chave. Confira o SHA-256 do certificado:

```
200e97af9cc76c9d26923e531e8d8d24d4373ac203cd3feac4a94da0d711fe45
```

```bash
apksigner verify --print-certs lume-v<versão>.apk
```

O valor de `Signer #1 certificate SHA-256 digest` deve ser igual ao acima. O Obtainium também permite fixar essa
impressão digital nas opções do app.

## Compilar

Necessário JDK 21 e o SDK do Android.

```bash
git clone https://github.com/shovelcheco2/lume.git
cd lume
./gradlew assembleRelease
```

O APK sai em `app/build/outputs/apk/release/`. Sem propriedades de assinatura, o release usa a chave de debug. Para
assinar, defina `LUME_STORE_FILE`, `LUME_STORE_PASSWORD`, `LUME_KEY_ALIAS` e `LUME_KEY_PASSWORD` no
`~/.gradle/gradle.properties` ou com `-P`. Nunca versione o keystore nem as senhas.

Para rodar a verificação usada no CI: `./gradlew assembleDebug testDebugUnitTest`.

O workflow `.github/workflows/release.yml` compila e publica o APK quando uma tag `v*` é enviada.

## Perguntas frequentes

**O Lume tem vínculo com a Apple?**
Não. É um projeto independente. O visual é inspirado no app de fotos do iOS, mas nenhuma fonte, ícone ou código da
Apple é usado.

**Por que só Android 14 ou mais novo?**
O Lume usa o acesso parcial a fotos e vídeos do Android 14 e APIs recentes de mídia e de gráficos. Versões
anteriores ficariam fora do que o app promete.

**O Lume envia minhas fotos para algum lugar?**
Não. Veja [Privacidade](#privacidade): a rede serve só para o fundo do mapa e para o download dos modelos do ML Kit.

**Por que precisa do Google Play services?**
Busca por conteúdo, OCR e detecção de rostos usam o ML Kit, que roda no aparelho mas é entregue pelo Google Play
services. Sem ele, o app abre e mostra a fototeca, mas esses recursos não funcionam.

**Funciona sem internet?**
Sim, depois que os modelos do ML Kit foram baixados. Sem internet, o mapa não mostra o fundo.

**Posso usar em tablet ou dobrável?**
Roda, mas o layout é pensado para celular. Telas grandes e a tela externa de dobráveis ainda não têm ajuste próprio.

## Desenvolvimento

Desenvolvido com auxílio de ferramentas de IA.

## Créditos

- **Vidro líquido:** código adaptado de [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass), de
  Kyant (Apache-2.0).
- **Fonte:** [Inter](https://github.com/rsms/inter), de The Inter Project Authors (SIL OFL 1.1). Texto da licença em
  `third_party/Inter-LICENSE.txt`.
- **Mapa:** [MapLibre Native](https://github.com/maplibre/maplibre-native) (BSD 2-Clause). Tiles e estilos do
  [OpenFreeMap](https://openfreemap.org), com dados do
  [OpenStreetMap](https://www.openstreetmap.org/copyright) (ODbL) e esquema do
  [OpenMapTiles](https://openmaptiles.org) (CC BY 4.0).
- **Nomes de lugares offline:** [GeoNames](https://www.geonames.org/) (CC BY 4.0).
- **Rostos:** modelo [MobileFaceNet_TF](https://github.com/sirius-ai/MobileFaceNet_TF), de sirius-ai (Apache-2.0),
  convertido para TensorFlow Lite.
- **Músicas da apresentação (CC0):** "Merfolk Music Box", de Komiku; "Beach" e "Softly", de Loyalty Freak Music.
- **Bibliotecas (Apache-2.0):** AndroidX, Jetpack Compose, Media3, Room, Hilt, Coil, Telephoto, Haze, Backdrop e
  Shapes (Kyant), Kotlin e kotlinx.coroutines.
- **ML Kit e Google Play services:** sob os termos do Google; os modelos são baixados no aparelho.

Os avisos completos estão em [`NOTICE`](NOTICE).

### Mídia das capturas

As capturas foram feitas em um aparelho real com uma fototeca de demonstração, só com mídia livre: imagens da NASA (domínio público), fotos do Wikimedia Commons (domínio público, CC0 e CC BY) e os trailers de *Big Buck Bunny* e *Sintel* (© Blender Foundation, CC BY 3.0). Autor, licença e fonte de cada arquivo: [`fastlane/metadata/android/CREDITS.md`](fastlane/metadata/android/CREDITS.md).

## Licença

[Apache License 2.0](LICENSE). Avisos de terceiros em [`NOTICE`](NOTICE).

---

Projeto independente, sem vínculo com a Apple. Nenhuma fonte, ícone ou código da Apple é usado.
