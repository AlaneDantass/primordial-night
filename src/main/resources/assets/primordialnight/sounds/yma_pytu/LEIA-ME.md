# Sons do Ymã-Pytũ

Coloque aqui os arquivos `.ogg` do boss. Hoje o `sounds.json` aponta para sons do
próprio Minecraft como substitutos, então o jogo já toca algo mesmo sem os arquivos.

| Evento (ModSounds)           | Arquivo esperado              | Substituto atual           |
|------------------------------|-------------------------------|----------------------------|
| `YMA_PYTU_ROAR`              | `roar.ogg`                    | `entity.ravager.roar`      |
| `YMA_PYTU_PHASE_TRANSITION`  | `phase_transition.ogg`        | `entity.wither.spawn`      |
| `YMA_PYTU_STOMP`             | `stomp.ogg`                   | `entity.generic.explode`   |

## Como trocar o substituto pelo arquivo

1. Salve o arquivo nesta pasta (ex.: `roar.ogg`). Formato: Ogg Vorbis, **mono**
   (som em estéreo não diminui com a distância no Minecraft).
2. Em `assets/primordialnight/sounds.json`, troque a entrada do evento:

   ```json
   { "name": "minecraft:entity.ravager.roar", "type": "event" }
   ```

   por:

   ```json
   "primordialnight:yma_pytu/roar"
   ```

3. Para variar o som, coloque mais de um arquivo (`roar1.ogg`, `roar2.ogg`) e liste
   os dois em `"sounds"`; o jogo sorteia um a cada vez.

Este arquivo `.md` é ignorado pelo jogo.
