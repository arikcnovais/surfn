# SURFN 2000 — créditos / credits

Quem fez o jogo e o que ele realmente tem: seção **Jogo / Game** abaixo.
O resto do arquivo cobre o áudio licenciado.

Who made the game and what it actually contains: see **Jogo / Game** below.
The rest of this file covers the licensed audio.

## Áudio / Audio

O áudio do SURFN 2000 usa faixas e efeitos de bibliotecas públicas e de artistas
que liberaram o material para projetos não comerciais. Cada arquivo está em
`audio/` e cada licença está repetida em `audio/manifest.json`.

This game is free and non-commercial. If any creator wants their work removed,
we will remove it from the next build — no argument, no delay.

## Jogo / Game

**SURFN 2000** foi criado por **FloatingSkies**, também conhecido como
**Arikcnovais** e **azzynovais** — os três nicks são a mesma pessoa. Código,
arte, level design, texto, direção e o site do jogo são dele.

**SURFN 2000** was created by **FloatingSkies**, also known as **Arikcnovais**
and **azzynovais** (all three names are the same person): code, art, level
design, writing, direction and the game's site.

O que está no jogo, para os créditos baterem com o que existe:

- 10 capítulos de carreira em 7 mapas (Pool Day, Iceworld, Lagoa, Dust Surf,
  Assault, Templo e Heaven), cada um com sua prova de minigame.
- 5 capítulos d'A Lenda contra o Cação, com dificuldade própria e trilha BLACK ROSE.
- Pós-game livre: vila com NPCs e horários, festas, conquistas, fitas, bônus,
  RELÍQUIAS, modo REMIX e o arquivo escondido do modem dourado.
- O protagonista é o tubarão de `spritesheets/shark protagonist v4
  spritesheet.png`, recortado por `tools/slice_shark.py` em 8 poses
  (cruzeiro, carve, boost, ar e queda), com nove colorações tiradas de
  tubarões reais (branco, tigre, azul, martelo, limão, lixa, baleia, salmão e
  ponta-branca). Camisa, calça e cabelo são camadas transparentes geradas a
  partir da arte: 15 camisas, 14 calças e 14 cores de cabelo. As sete cores
  extras são turquesa, vermelho, vermelho Debian, ciano, laranja Ubuntu, azul
  celeste e verde Manjaro, recoloridas por `tools/recolor_layers.py`.
- Acessórios pré-renderizados por `tools/gen_accessories.py` (13 PNGs, pixel
  art 32×32 com contorno escuro e sombreamento sólido, no espírito do pixel
  art GBA/Habbo, sem dither): óculos de avô do Kaká, chapéu da Bruxinha, elmo
  dourado do Rei, boné da lan do Naldo, óculos escuros do Zé, viseira da Tia,
  headset do EXE, auréola da Lenda, bandana, tapa-olho, máscara de snorkel e
  óculos simples. Cada frame tem uma âncora de cabeça e os acessórios usam uma
  mola com amortecimento para acompanhar curvas, saltos e quedas. Retratos e
  riders usam `CAST_LOOK`, então o look do diálogo é o mesmo da água. A folha é
  desenhada de perfil, então a direção é o espelhamento horizontal e a
  animação vem do que a prancha está fazendo, não de um ponto cardeal. Sem
  personagens licenciados de terceiros.
  Ondas, props, retratos, ícones e papéis de parede saem dos geradores em
  `tools/`. O terreno é desenhado proceduralmente em pixels (diamantes
  isométricos empilhados, paredões de recife, coral e algas) a partir do
  renderizador de mundo de **Oceanidatic**, também de FloatingSkies, adaptado
  ao clima de praia do SURFN 2000. O cenário é submerso: a coluna d'água, os
  feixes de luz, as cáusticas, o recife ao fundo, as algas, as águas-vivas e os
  cardumes vêm do backdrop de **Oceanidatic** (`js/game/sky.js` e
  `js/game/sealife.js`), reescrito em `js/surf/underwater.js`. A iluminação
  dinâmica vem de **Journey to the Skies**.
- O favicon (`assets/favicon.png`) é um recorte da cabeça do tubarão feito por
  `tools/gen_favicon.py`.
- O motor é o **Paperwing**, o mini engine do projeto skyblock, com áudio e
  fallback sintetizado próprios.
- Tipografia: **Comic Relief** (The Comic Relief Project Authors), SIL Open Font
  License 1.1 — `assets/fonts/OFL.txt`. Os `.woff2` ficam em `assets/fonts/` e
  entram no build único como data URI, então o jogo abre sem internet.
- Sem login, sem anúncio, sem servidor: o progresso fica no `localStorage` do
  navegador, chave `surfn-2000-save-v1`.
- `dev.html` é a entrada modular; `python3 tools/build_single.py` gera o
  `index.html` único, com tudo embutido (inclusive o favicon).

## Música / Music

Todas as faixas são instrumentais (sem letra ou com vozes mínimas), no clima de
bossa nova, surf e lan house brasileira. São CC0 ou CC BY: podem ser usadas e
monetizadas, com crédito quando a licença pede.

| Faixa | Artista | Ano | Licença | Fonte |
| --- | --- | --- | --- | --- |
| **Mad Bossa** | Spring Spring (Julie Damsgaard) | 2021 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/mad-bossa) |
| **Along the Way** | congusbongus | 2023 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [OpenGameArt](https://opengameart.org/content/along-the-way) |
| **Happy Ukelele Island Surfing Theme** | Tarush Singhal | 2022 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/happy-ukelele-island-surfing-theme) |
| **Funky House** | Of Far Different Nature | 2019 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/funky-house) |
| **Bossa Nova** | migfus20 | 2021 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | [OpenGameArt](https://opengameart.org/content/bossa-nova-0) |
| **Sky Blue Street** | MintoDog | 2024 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/sky-blue-street) |
| **Hot Roadway [Remake]** | MintoDog | 2024 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/hot-roadway-remake) |
| **Feel Good Island Loop** | Brandon Morris / AntumDeluge | 2024 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/feel-good-island-loop) |
| **Nautilus** | poinl | 2016 | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) | [OpenGameArt](https://opengameart.org/content/nautilus) |

Créditos exigidos pelas licenças CC BY:

- **Along the Way** — congusbongus, licenciado sob
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
  Fonte: <https://opengameart.org/content/along-the-way>.
- **Bossa Nova** — migfus20, licenciado sob
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
  Fonte: <https://opengameart.org/content/bossa-nova-0>.

As faixas CC0 (Mad Bossa, Happy Ukelele Island Surfing Theme, Funky House) são
dedicadas ao domínio público; o crédito acima é cortesia, não obrigação.

As antigas faixas do Waterflame, NemesisTheory e Aerologic foram retiradas do
jogo e não entram mais no build. Os arquivos continuam em `audio/music/` apenas
como histórico local e podem ser apagados sem afetar o jogo.

`audio/manifest.json` agrupa a trilha em playlists pequenas por tema. O jogo
toca a lista e avança para a próxima faixa quando a música termina, em vez de
repetir um arquivo para sempre. O fallback sintetizado continua disponível.

## Efeitos / Sound effects

The sound-effect library is **CC0 1.0** (public domain dedication) unless noted:

- **Kenney — Interface Sounds**  
  <https://kenney.nl/assets/interface-sounds>  
  License: [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)

- **Wayzata Technology — Sound Effects / Sound Effects 2**  
  <https://archive.org/details/Sound_Effects>  
  <https://archive.org/details/Sound_Effects_2>  
  License: [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)

- **56k Dialup Modem Sound**  
  <https://archive.org/details/56kModem56kDialupModemSound>  
  License: [Public Domain Mark 1.0](https://creativecommons.org/publicdomain/mark/1.0/)

Files used: `click`, `digital-beep`, `wrong`, `telegram`, `camera`,
`slide-whistle`, `boink`, `boing`, `splash`, `big-splash`, `wave`, `tada`,
`space-gun`, `laser`, `wind-chime`, `type-return`, `phone`, `ding`, `pop`,
`buzzer`, `chime`, `whoosh`, `coin`, `dialup`, plus the CC0 Kenney UI set
(`kenney-click`, `kenney-confirm`, `kenney-error`, `kenney-open`).

The old spoken-word cues (`yes`, `uh-oh`) and the crowd `applause` are no
longer in the mix: they were the loudest, most grating part of the game.

The synthesized fallback in `js/engine/audio.js` remains available if a sample
fails to load or the browser blocks audio.

## Pedido de remoção / Takedown request

If you are a creator (or represent one) and want a track or sound removed:

1. Open an issue in this project or contact the project maintainer.
2. Include the track/sound name and the source URL above.
3. We will remove the file and its manifest entry from the next build.

No license fee is claimed over the credited works. All rights remain with their
respective creators. The code and original art of SURFN 2000 belong to
FloatingSkies (Arikcnovais / azzynovais) and are separate from these audio
assets, which stay under the licenses listed above.
