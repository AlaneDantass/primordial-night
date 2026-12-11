# Roteiro da luta — Yma-Pytũ, a Primeira Noite

Este roteiro descreve a jornada completa, do Ender Dragon até a morte de Yma-Pytũ, como está implementada na branch `feat/altar-bussola`.

---

## Ato 0 — O apelo dos Endermans

1. O jogador derrota o **Ender Dragon**. O Ovo do Dragão **não fica** sobre o portal: assim que surge, os Endermans o levam (partículas + som de teletransporte).
2. O jogador entra no portal de saída e volta ao mundo principal.
3. Na primeira vez que isso acontece, surge um **Baú do Fim** (Ender Chest) ao lado do jogador, com a mensagem:
   *"Um Baú do Fim surgiu ao seu lado. Os Endermans deixaram algo para você."*
4. Dentro do baú (inventário de Ender Chest do jogador):
   - **Ovo do Dragão** — a chave do ritual
   - **Bússola do Vazio** (Olho de Pytũ)
   - **2× Purpur Pillar** — base do Totem (Crying Obsidian também serve)
   - **2× End Stone Bricks** — braços do Totem
   - **Livro "Um apelo do Fim"**, assinado por *Endermans*:
     > Nos livre desse tormento.
     >
     > Siga a Bússola do Vazio até a marca no chão do Fim. Erga o Totem sobre ela e toque-o com o Ovo do Dragão.

**Código:** `procedures/EndermanPleaGiftProcedure.java`, `ModEvents` (`LivingDeathEvent` do dragão + tick do End para recolher o ovo; `PlayerRespawnEvent` com `isEndConquered()` para o baú). O kit é entregue uma única vez por jogador.

---

## Ato 1 — O altar

- Ao iniciar o servidor, o mod gera no The End um **altar 3×3**: Lodestone no centro e Crying Obsidian ao redor.
- A posição **muda de mundo para mundo** (vem da seed): sempre na ilha principal, entre 60 e 90 blocos do centro, fora do anel de pilares.
- **Bússola do Vazio:** usada no End, mostra na action bar as coordenadas exatas (X, Y, Z) do altar. Fora do End: *"O Olho de Pytũ só desperta no The End!"*

**Código:** `ModEvents.onServerStarted`, `EndCompassItem`.

---

## Ato 2 — O ritual

1. Monte o **Totem em T** em cima do Lodestone:
   - 2 blocos de base empilhados (Purpur Pillar ou Crying Obsidian);
   - 1 End Stone Bricks de cada lado do bloco de cima (eixo X ou Z).
2. Com o **Ovo do Dragão na mão**, clique no bloco de cima do Totem.
3. Se o Totem não estiver sobre o altar: *"O Totem só pode ser ativado sobre a marcação do Altar de Pytũ!"*
4. Sobre o altar: o Totem se desfaz, surge o **Santuário** (arena circular de raio 16, chão de End Stone Bricks, muro de Crying Obsidian) e **Yma-Pytũ desperta** (300 de vida). O jogador continua com o ovo.
5. Ao despertar, o boss fala (uma frase a cada 2 s, sem parar de lutar):
   - *"Então foi você que ouviu os Endermans..."*
   - *"Não gosto nada do que você está fazendo."*
   - *"Você não vai conseguir salvá-los."*
   - *"Você é só mais um que vai morrer pelo tormento dos outros."*

---

## Ato 3 — Fase 1: "O Peso do Silêncio" (100% → 50%)

| Golpe | Quando | Efeito | Como reagir |
|---|---|---|---|
| Soco | alvo no alcance | prepara ~0,65 s e fica curvado ~1,25 s depois | revide na recuperação |
| Pisão Abissal | alvo a ≤ 5 blocos | 8 de dano em área + arremesso para cima, recarga 3 s | afaste-se ao ver o pisão |
| Teleporte | alvo a ≥ 12 blocos | some (~1 s) e reaparece 2 blocos atrás do alvo, recarga 5 s | não fuja para longe à toa |

---

## Ato 4 — Transformação: Fúria (≤ 50%)

- O céu escurece e o boss para por **6,6 s**, tocando a transformação. **Presas do Evocador** nascem em anéis ao redor dele para ninguém chegar perto.
- Depois disso fica **35% mais rápido** e ganha:
  - **Soco segurado** (metade das vezes): segura o braço ~1,45 s antes de descer, para quebrar o ritmo de quem tenta esquivar.
  - **Orbe de Gravidade** (quando o alvo está longe, recarga 2,5 s): dano + Levitação + Escuridão.

---

## Ato 5 — O Último Suspiro (20 de vida)

O boss **não morre** antes disso: no End, o golpe que o levaria abaixo de 20 de vida é limitado a 20 (`/kill` e o vazio ignoram essa trava).

### Introdução (3 s)
O boss fica invulnerável, parado, cercado de Presas do Evocador:
1. *"Basta! Vocês acham que me venceram?"*
2. *"Sintam o peso da Primeira Noite!"* → **onda de choque** (sonic boom) arremessa todos a até 24 blocos contra o muro do Santuário, sem dano.
3. *"Esta arena é pequena demais para o nosso fim..."*
4. *"Venham. Testemunhem meu verdadeiro trono!"*

Durante a introdução a nova arena é construída aos poucos, para não travar o servidor.

### A nova arena (centro da ilha)
- O Santuário antigo se desfaz.
- O boss aparece **onde ficava o Ovo do Dragão** (topo do pódio); os jogadores próximos são teleportados a 12 blocos dele, olhando para ele.
- **Arena do Dragão**, raio 50, com os pilares de obsidiana dentro:
  - muro de Crying Obsidian com **fogo eterno** (Netherrack) no topo;
  - **centenas de cabeças** (esqueleto, Steve e dragão) no topo e na face interna do muro, acima da altura do jogador;
  - 8 postes com cabeças de dragão.
- O **portal de saída se fecha**: *"O portal se fechou. Ninguém escapa enquanto Yma-Pytũ viver."*
- **Cristais do Fim renascem** no topo de cada pilar, com raios apontando para cima da cabeça do boss.
  - Título: *"Os Cristais do Fim despertaram! — Destrua os cristais: eles curam Yma-Pytũ"*
  - Cada cristal vivo cura **0,25 de vida por segundo**, até no máximo 50%.

### Durante a luta final
- O boss anda pela arena (sem sair dela) e provoca a cada 15–25 s:
  *"Essa arena é minha!"*, *"Você é fraco."*, *"O Dragão do Fim nunca vai se comparar a mim!"*, *"Seus cristais, minha força."*, *"Ajoelhe-se diante da Primeira Noite."*, *"Fuja enquanto ainda pode... ah, o portal está fechado."*
- **3 Endermans cativos** ficam parados na arena (1 de vida cada). De tempos em tempos um deles implora:
  *"Nos salve desse tormento... utilize nossos olhos!"*
- Cada Enderman morto solta um **Olho do Fim**.
- **Olho do Fim:** usado a até 32 blocos do boss, sobe em um rastro de luz e estoura sobre ele, deixando-o **paralisado por 4 s**: *"Você me paralisou!!!"*
  - Paralisado ele **leva dano normalmente** e não solta presas: é a janela para golpear.
  - Depois fica **10 s imune**: *"Yma-Pytũ ainda resiste ao olhar do Fim..."* (o olho não é gasto).

### Cristais destruídos
- Título: *"Os cristais caíram! — Yma-Pytũ está enfraquecido"*
- O boss entra na fase **Vulnerável** e passa a causar **metade do dano** (soco, pisão e orbe).

---

## Ato 6 — A morte (10 s, estilo Ender Dragon)

1. O rugido de morte do dragão ecoa no mundo inteiro.
2. O boss sobe devagar, com **raios de luz branca e roxa** saindo do peito.
3. Rajadas de XP a partir de 7,5 s (6000 no total) e explosões no último segundo.
4. Ao fim:
   - a **Voidblade** cai no ponto onde o boss morreu (no chão, não lá no alto), dá um pulinho e cai com gravidade, brilhando. Se o ponto for em cima do portal, ela é afastada para 6 blocos do centro; sobre o vazio, fica flutuando para não se perder;
   - a Arena do Dragão se desfaz (o chão vira End Stone);
   - os Endermans cativos restantes somem;
   - *"O portal do End se reabriu."*

---

## Comandos úteis para testar

```
/execute in minecraft:the_end run tp @s 0 80 0
/give @s dragon_egg
/data merge entity @e[type=primordialnight:yma_pytu_boss,limit=1] {Health:140f}   (pula para a fúria; espere ~7 s)
/data merge entity @e[type=primordialnight:yma_pytu_boss,limit=1] {Health:25f}    (depois, bata uma vez: último suspiro)
/kill @e[type=primordialnight:yma_pytu_boss]
```
