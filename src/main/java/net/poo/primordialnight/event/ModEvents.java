package net.poo.primordialnight.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.ModEntities;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import net.poo.primordialnight.entity.enums.BossPhase;
import net.poo.primordialnight.item.custom.EndCompassItem;
import net.poo.primordialnight.procedures.DragonArenaFinalStandProcedure;
import net.poo.primordialnight.procedures.EndermanPleaGiftProcedure;
import net.poo.primordialnight.procedures.SanctuaryArenaBuilderProcedure;
import net.poo.primordialnight.procedures.TotemStructureValidator;
import net.poo.primordialnight.procedures.exceptions.InvalidTotemStructureException;

/**
 * Listens to Forge game events on the main Forge Event Bus.
 * Implements the Team's Totem + Ender Dragon Egg Summoning Ritual.
 *
 * Responsible: Dev 4
 * OOP Concepts: Event-Driven Architecture (@SubscribeEvent), delegation to TotemStructureValidator
 * and SanctuaryArenaBuilderProcedure.
 *
 * Reference:
 * - Yma-Pytu, A Primeira Noite.pdf (Section 2.B)
 * - GUIA_BOAS_PRATICAS_ROMHENRI.md (Section 6.4 & Section 7 #6 Dimension check)
 */
@Mod.EventBusSubscriber(modid = PrimordialNightMod.MOD_ID)
public class ModEvents {

    private static final int TOTEM_HEIGHT = 2;
    private static final int DEFAULT_ALTAR_Y = 65;
    // Radius 60-90 keeps the altar on the main End island, outside the obsidian pillars (~radius 42) and away from the exit portal.
    private static final int MIN_ALTAR_RADIUS = 60;
    private static final int MAX_ALTAR_RADIUS = 90;
    private static final float VULNERABLE_DAMAGE_MULTIPLIER = 0.5F;
    private static final double ENDERMAN_DROP_BOSS_RADIUS = 160.0D;
    private static final double EYE_STUN_RANGE = 32.0D;
    private static final long ALTAR_SEED_SALT = 0x5079747550797475L;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel endLevel = event.getServer().getLevel(Level.END);
        if (endLevel == null) {
            return;
        }

        BlockPos column = computeAltarColumn(endLevel.getSeed());
        int x = column.getX();
        int z = column.getZ();
        endLevel.getChunk(x >> 4, z >> 4);

        int surfaceY = endLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int altarY = (surfaceY > endLevel.getMinBuildHeight()) ? surfaceY - 1 : DEFAULT_ALTAR_Y;
        BlockPos centerPos = new BlockPos(x, altarY, z);
        EndCompassItem.sanctuaryGroundPos = centerPos;

        if (!endLevel.getBlockState(centerPos).is(Blocks.LODESTONE)) {
            buildSanctuaryAltar(endLevel, centerPos);
        }
    }

    private static BlockPos computeAltarColumn(long seed) {
        RandomSource random = RandomSource.create(seed ^ ALTAR_SEED_SALT);
        double angle = random.nextDouble() * Math.PI * 2.0;
        int radius = Mth.nextInt(random, MIN_ALTAR_RADIUS, MAX_ALTAR_RADIUS);
        return new BlockPos(Mth.floor(Math.cos(angle) * radius), 0, Mth.floor(Math.sin(angle) * radius));
    }

    private static void buildSanctuaryAltar(ServerLevel level, BlockPos centerPos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos floorPos = centerPos.offset(dx, 0, dz);
                level.setBlock(floorPos.below(), Blocks.END_STONE.defaultBlockState(), 3);
                level.setBlock(floorPos, (dx == 0 && dz == 0 ? Blocks.LODESTONE : Blocks.CRYING_OBSIDIAN).defaultBlockState(), 3);
                level.removeBlock(floorPos.above(), false);
                level.removeBlock(floorPos.above(2), false);
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlockWithDragonEgg(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level.isClientSide()) {
            return;
        }

        // Only allow summoning inside The End dimension
        if (!level.dimension().location().equals(Level.END.location())) {
            return;
        }

        ItemStack heldStack = event.getItemStack();
        if (!heldStack.is(Items.DRAGON_EGG)) {
            return;
        }

        BlockPos clickedPos = event.getPos();
        BlockPos totemGroundPos = clickedPos.below(TOTEM_HEIGHT);
        boolean clickedOnAltar = totemGroundPos.equals(EndCompassItem.sanctuaryGroundPos);

        //! Tratamento de exceção na leitura do Totem
        /*O validador lança InvalidTotemStructureException quando o Totem está incompleto. Aqui capturamos o erro:
        se o jogador está montando o Totem em cima do Altar de Pytũ, cancelamos a colocação do ovo (para ele não perder
        a relíquia) e mostramos na tela o que está faltando. Longe do altar o ovo é colocado normalmente, como no jogo base.*/
        try {
            TotemStructureValidator.validateTotemStructure(level, clickedPos);
        } catch (InvalidTotemStructureException exception) {
            if (clickedOnAltar) {
                event.setCanceled(true);
                event.getEntity().displayClientMessage(Component.literal(exception.getMessage()), true);
            }
            return;
        }

        if (!clickedOnAltar || !level.getBlockState(totemGroundPos).is(Blocks.LODESTONE)) {
            event.setCanceled(true);
            event.getEntity().displayClientMessage(Component.literal("O Totem só pode ser ativado sobre a marcação do Altar de Pytũ!"), true);
            return;
        }

        if (level instanceof ServerLevel serverLevel) {
            Player player = event.getEntity();

            // 1. Cancel default Dragon Egg placement so the player keeps the unique Dragon Egg in hand!
            event.setCanceled(true);

            //! Tratamento de exceção na construção da arena e na invocação do boss
            /*O ritual mexe em milhares de blocos de uma vez (desmonta o Totem e ergue a arena) e cria o boss no mundo.
            Se algo der errado no meio do caminho (um chunk que não carregou, outro mod mexendo nos mesmos blocos),
            o Minecraft lança uma RuntimeException e, sem tratamento, o servidor inteiro cairia. Com o try/catch o erro
            vai para o log com todos os detalhes, o jogador é avisado na tela e o jogo continua. O ovo do dragão
            não se perde, porque a colocação dele já foi cancelada no passo 1.*/
            try {
                // 2. Dismantle the 4 Totem blocks with purple particles and thunder
                TotemStructureValidator.dismantleTotemStructure(serverLevel, clickedPos);

                // 3. Build the circular Sanctuary of the First Night arena around the ritual site
                SanctuaryArenaBuilderProcedure.buildCircularSanctuaryArena(serverLevel, clickedPos.below());

                // 4. Spawn Yma-Pytu in the center of the new arena
                YmaPytuBossEntity bossEntity = ModEntities.YMA_PYTU_BOSS.get().create(serverLevel);
                if (bossEntity != null) {
                    BlockPos spawnPos = clickedPos.below();
                    bossEntity.setSanctuaryArenaCenter(spawnPos);
                    bossEntity.moveTo(spawnPos.getX() + 0.5, spawnPos.getY() + 1.0, spawnPos.getZ() + 0.5, 0.0F, 0.0F);
                    serverLevel.sendParticles(ParticleTypes.PORTAL, spawnPos.getX() + 0.5, spawnPos.getY() + 1.5, spawnPos.getZ() + 0.5, 40, 1.0, 1.0, 1.0, 0.2);
                    serverLevel.playSound(null, spawnPos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2.0F, 0.8F);
                    bossEntity.startSummonDialogue();
                    serverLevel.addFreshEntity(bossEntity);
                }
            } catch (RuntimeException exception) {
                PrimordialNightMod.LOGGER.error("Falha no ritual do Totem em {}", clickedPos, exception);
                player.displayClientMessage(Component.literal("O ritual falhou... a Primeira Noite não respondeu. Tente de novo."), true);
            }
        }
    }

    // Com os cristais destruídos, Yma-Pytũ enfraquece: todo dano que ele causa cai pela metade
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof YmaPytuBossEntity boss && boss.getBossPhase() == BossPhase.VULNERABLE) {
            event.setAmount(event.getAmount() * VULNERABLE_DAMAGE_MULTIPLIER);
        }
    }

    // Durante o último suspiro os Endermen soltam um Olho do Fim ao morrer
    @SubscribeEvent
    public static void onEndermanDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof EnderMan enderman)
                || !(enderman.level() instanceof ServerLevel serverLevel) || serverLevel.dimension() != Level.END) {
            return;
        }
        AABB area = enderman.getBoundingBox().inflate(ENDERMAN_DROP_BOSS_RADIUS);
        boolean finalStandActive = !serverLevel.getEntitiesOfClass(YmaPytuBossEntity.class, area,
                boss -> boss.isAlive() && boss.isFinalStandStarted()).isEmpty();
        if (finalStandActive) {
            event.getDrops().add(new ItemEntity(serverLevel, enderman.getX(), enderman.getY(), enderman.getZ(),
                    new ItemStack(Items.ENDER_EYE)));
        }
    }

    // O ovo do Dragão não fica no portal: ao morrer o Dragão, abre-se a janela em que ele é removido
    @SubscribeEvent
    public static void onEnderDragonDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof EnderDragon dragon && dragon.level() instanceof ServerLevel serverLevel
                && serverLevel.dimension() == Level.END) {
            EndermanPleaGiftProcedure.openEggRemovalWindow(serverLevel);
        }
    }

    @SubscribeEvent
    public static void onEndLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel serverLevel) {
            EndermanPleaGiftProcedure.removePodiumEgg(serverLevel);
        }
    }

    // Sair do Fim pelo portal de saída (só existe com o Dragão derrotado) rende o presente dos Endermans
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) {
            EndermanPleaGiftProcedure.giveGift(player);
        }
    }

    // Um Olho do Fim usado perto de Yma-Pytũ a paraliza; sem boss por perto o comportamento é o do jogo base
    @SubscribeEvent
    public static void onEnderEyeUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel) || serverLevel.dimension() != Level.END
                || !event.getItemStack().is(Items.ENDER_EYE)) {
            return;
        }
        Player player = event.getEntity();
        YmaPytuBossEntity boss = serverLevel.getEntitiesOfClass(YmaPytuBossEntity.class,
                        player.getBoundingBox().inflate(EYE_STUN_RANGE), YmaPytuBossEntity::isAlive).stream()
                .min((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player)))
                .filter(found -> found.distanceToSqr(player) <= EYE_STUN_RANGE * EYE_STUN_RANGE)
                .orElse(null);
        if (boss == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!boss.canBeStunned()) {
            player.displayClientMessage(Component.literal("Yma-Pytũ ainda resiste ao olhar do Fim..."), true);
            return;
        }
        if (!player.getAbilities().instabuild) {
            event.getItemStack().shrink(1);
        }
        player.swing(event.getHand(), true);
        DragonArenaFinalStandProcedure.playEnderEyeEffect(serverLevel, player, boss);
        boss.stun(serverLevel);
    }
}
