<div align="center">

# Ymã-Pytũ: The First Night

**A two-phase boss fight in The End, inspired by Tupi-Guarani cosmogony.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62b47a?style=flat-square)
![Forge](https://img.shields.io/badge/Forge-47.3.5-1e2a3a?style=flat-square)
![Java](https://img.shields.io/badge/Java-17-b07219?style=flat-square)
![Version](https://img.shields.io/badge/version-1.0.0-7b3fe4?style=flat-square)
![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)

[Download](https://github.com/AlaneDantass/primordial-night/releases) · [Fight guide (PT-BR)](_docs/ROTEIRO_LUTA_YMA_PYTU.md) · [Report a bug](https://github.com/AlaneDantass/primordial-night/issues)

<img src="_docs/screenshots/phase2.jpg" alt="Ymã-Pytũ in its second phase" width="720">

</div>

> Before the sun (*Kuaray*) or the earth existed, everything was **Ymã-Pytũ**: the First Night, the silent primordial darkness. When the Overworld and the Nether were lit, that darkness retreated to the edge of the cosmos and petrified in the floating islands of The End. Now the Endermen beg for help.

---

## About

**Ymã-Pytũ** adds a single, handcrafted boss encounter that begins *after* the Ender Dragon. Follow the Endermen's plea, raise an ancestral Totem on a hidden altar, and awaken a titanic void golem that fights in two phases and a final stand around the Dragon's podium.

It is a light mod: no new ores, no worldgen clutter. Everything happens in The End.

## Features

- **A new boss:** Ymã-Pytũ, a 3.8-block void golem with **300 HP**, 10 armor, full knockback resistance and a purple boss bar.
- **Two phases and a final stand:**
  - **Phase 1, The Weight of Silence:** heavy punches, the **Void Slam** shockwave and the **Shadow Step** teleport behind you.
  - **Phase 2, The Primordial Collapse (below 50% HP):** the sky darkens, the body breaks apart, it becomes 35% faster and fires **Zero-Gravity Orbs** (Levitation + Darkness).
  - **The Last Breath:** a scripted finale in a new arena around the Dragon's podium, with healing End Crystals, captive Endermen and a way to stun the boss.
- **A summoning ritual:** a T-shaped Totem activated with the **Dragon Egg**. You keep the egg.
- **The Eye of Pytũ:** a compass that shows the exact coordinates of the altar in The End.
- **Legendary reward:** the **Blade of Pytũ**, a sword stronger than netherite that inflicts Darkness and Slowness and grants the boss's Shadow Step dash on right-click.
- **Custom 3D model and animations** made in Blockbench (idle, walk, attacks, enrage, teleport and an Ender Dragon-style death).
- **Translations:** English and Brazilian Portuguese.

## Screenshots

| Awakening | Phase 1 | Phase 2 |
| :---: | :---: | :---: |
| <img src="_docs/screenshots/awakening.jpg" width="260"> | <img src="_docs/screenshots/phase1.jpg" width="260"> | <img src="_docs/screenshots/phase2.jpg" width="260"> |

## How to summon

1. **Defeat the Ender Dragon** and go back through the exit portal. The Endermen leave you an **Ender Chest** with the Dragon Egg, the Eye of Pytũ, the Totem blocks and a letter.
2. **Follow the Eye of Pytũ** in The End. It shows the X/Y/Z of the altar (a Lodestone surrounded by Crying Obsidian).
3. **Build the Totem on the Lodestone:** 2 stacked blocks of **Purpur Pillar** or **Crying Obsidian**, with one **End Stone Bricks** on each side of the top block.
4. **Right-click the top of the Totem with the Dragon Egg.** The Sanctuary arena rises and the First Night awakens.

If the Totem is wrong, the game tells you which part is missing.

<details>
<summary><b>Eye of Pytũ recipe</b></summary>

```
Ender Pearl    | Crying Obsidian | Ender Pearl
Crying Obsidian| Compass         | Crying Obsidian
Ender Pearl    | Crying Obsidian | Ender Pearl
```
</details>

<details>
<summary><b>Spoilers: the Last Breath</b></summary>

At 20 HP the boss refuses to die. It throws everyone against the arena wall, tears down the Sanctuary and rebuilds a much bigger arena around the Dragon's podium. The exit portal closes and the End Crystals return, healing it while they live.

- Destroy the crystals: without them the boss becomes **Vulnerable** and deals half damage.
- Kill the captive Endermen: each one drops an **Eye of Ender**. Use it within 32 blocks of the boss to **stun it for 4 seconds**.
- When it finally falls, it rises like the Ender Dragon and drops the Blade of Pytũ where it died.

The full script, with every line of dialogue, is in [`_docs/ROTEIRO_LUTA_YMA_PYTU.md`](_docs/ROTEIRO_LUTA_YMA_PYTU.md) (Portuguese).
</details>

## Installation

1. Install **Minecraft Forge 47.x for 1.20.1**.
2. Download the latest `primordialnight-x.x.x.jar` from [Releases](https://github.com/AlaneDantass/primordial-night/releases).
3. Put the `.jar` in your `.minecraft/mods` folder and launch the Forge profile.

**Multiplayer:** the mod must be installed on **both the server and every client**.

## FAQ

**Can I use it in an existing world?** Yes. The altar is generated in The End the first time the server starts with the mod.

**Will I lose my Dragon Egg?** No. The ritual cancels the egg placement, so it stays in your hand.

**Fabric or NeoForge?** Not planned for now. Only Forge 1.20.1 is supported.

**Can I put it in a modpack?** Yes, the mod is MIT licensed.

## Building from source

```bash
git clone https://github.com/AlaneDantass/primordial-night.git
cd primordial-night
./gradlew build        # the jar goes to build/libs/
./gradlew runClient    # opens a development client with the mod
```

Requires **JDK 17**. The Blockbench source files of the models are in [`blockbench/`](blockbench).

---

## 🇧🇷 Projeto acadêmico (POO, UFPB)

Este mod foi feito como trabalho final da disciplina de **Programação Orientada a Objetos (POO 26.2)** da Universidade Federal da Paraíba, Centro de Informática. A tabela abaixo mostra onde cada conceito de POO aparece no código.

| Conceito | Onde está no código |
| --- | --- |
| **Pacotes** | `net.poo.primordialnight` dividido em `entity` (`custom`, `ai`, `enums`, `exceptions`, `client`), `item`, `procedures`, `event`, `datagen`, `sound` e `util` |
| **Encapsulamento** | Atributos `private final` com getters em `AbstractBossAttack` e `BossPhase`; dados sincronizados via `SynchedEntityData` em `YmaPytuBossEntity` |
| **Herança** | `YmaPytuBossEntity extends Monster`, `VoidSlamAttack`/`GravityOrbAttack extends AbstractBossAttack`, `VoidbladeSwordItem extends SwordItem`, `YmaPytuModel extends HierarchicalModel`, exceções `extends Exception` |
| **Polimorfismo** | `@Override` de `customServerAiStep()`, `registerGoals()`, `hurtEnemy()`, `use()`, `getTextureLocation()`; `performAttack()` chama o `executeAttack()` de cada ataque |
| **Abstração e interface** | Interface `BossAttackAction` e classe abstrata `AbstractBossAttack` (Template Method) |
| **Enum tipado** | `BossPhase` (`PHASE_ONE`, `ENRAGED`, `VULNERABLE`) e `BossAnimation` |
| **Padrão Strategy** | `YmaPytuAttackGoal` percorre um `ArrayList<BossAttackAction>` e escolhe o ataque em tempo de execução |
| **Coleções** | `ArrayList` em `YmaPytuAttackGoal`, `YmaPytuModel` e `YmaPytuBossEntity`; `Set` em `TotemStructureValidator` |
| **Tratamento de exceções** | Exceções próprias `InvalidBossPhaseException`, `InvalidAttackTargetException` e `InvalidTotemStructureException`, tratadas com `try/catch` na leitura da fase, no golpe dos ataques, na validação do Totem e no ritual |

<details>
<summary><b>Estrutura do projeto</b></summary>

```text
src/main/java/net/poo/primordialnight/
├── PrimordialNightMod.java            # Classe principal @Mod (só registros)
├── block/ModBlocks.java               # DeferredRegister de blocos (Generics)
├── item/
│   ├── ModItems.java · ModToolTiers.java · ModCreativeModeTabs.java
│   └── custom/
│       ├── EndCompassItem.java        # Olho de Pytũ (mostra as coordenadas do altar)
│       └── VoidbladeSwordItem.java    # Lâmina de Pytũ (extends SwordItem)
├── entity/
│   ├── ModEntities.java
│   ├── enums/BossPhase.java · BossAnimation.java
│   ├── exceptions/InvalidBossPhaseException.java · InvalidAttackTargetException.java
│   ├── custom/YmaPytuBossEntity.java · GravityOrbProjectileEntity.java
│   ├── ai/attack/BossAttackAction.java · AbstractBossAttack.java · VoidSlamAttack.java · GravityOrbAttack.java
│   ├── ai/goal/YmaPytuAttackGoal.java · TeleportBehindTargetGoal.java
│   └── client/                        # Modelos, renderers e animações do Blockbench
├── procedures/
│   ├── TotemStructureValidator.java   # Valida o Totem em T
│   ├── SanctuaryArenaBuilderProcedure.java
│   ├── DragonArenaFinalStandProcedure.java
│   ├── EndermanPleaGiftProcedure.java
│   ├── VoidbladeShadowStepProcedure.java
│   └── exceptions/InvalidTotemStructureException.java
├── event/ModEvents.java · ModEventBusEvents.java · ModEventBusClientEvents.java
├── datagen/                           # Geração de receitas, loot tables e modelos de item
├── sound/ModSounds.java
└── util/ModTags.java
```
</details>

## Credits

- **Team:** Alane, Danilo, Arthur and Kalebe.
- **Lore:** Ymã-Pytũ, the First Night, from Tupi-Guarani cosmogony.
- **Architecture:** Estrutura arquitetural e padrões de convenções inspirados nos repositórios de Rômulo Henri ([@romhenri](https://github.com/romhenri)), `rise-modpack` e `drg-stock`.
- **Modding references:** Kaupenjoe (`Forge-Tutorial-1.20.X`), `Bosses-of-Mass-Destruction-FORGE`, `mirror-abyss`, `silver-samurai-boss`, `Astram_Anvishya_Asuram`, `AlexsMobs` and `boss-locator`.

## License

Released under the [MIT License](https://opensource.org/licenses/MIT).
