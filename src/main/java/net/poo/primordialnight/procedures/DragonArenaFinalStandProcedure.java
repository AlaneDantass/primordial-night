package net.poo.primordialnight.procedures;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ajudantes de mundo do "último suspiro" de Yma-Pytu no pódio do Dragão do End:
 * leva os jogadores para lá, quebra o portal de saída, renasce os Cristais do Fim
 * nos pilares de obsidiana e restaura o portal quando o boss morre.
 * <p>
 * Responsible: Dev 1
 * OOP Concepts: Single Responsibility Principle, static helper methods, named constants (no magic numbers).
 */
public class DragonArenaFinalStandProcedure {

    public static final double MESSAGE_RADIUS = 128.0D;
    public static final double PLAYER_GATHER_RADIUS = 64.0D;
    public static final int PLAYER_LANDING_RADIUS = 12;
    public static final int CRYSTAL_SEARCH_HORIZONTAL = 80;
    public static final int CRYSTAL_SEARCH_VERTICAL = 128;
    public static final int DRAGON_ARENA_RADIUS = 50; //abraça os pilares de obsidiana (~42 blocos do centro)
    public static final int PODIUM_CLEAR_RADIUS = 6;
    public static final int WALL_HEIGHT = 3;
    public static final int ARENA_POST_COUNT = 8;
    public static final int ARENA_POST_RADIUS = 18;

    private static final int ISLAND_SAMPLE_OFFSET = 10; //amostra a altura da ilha principal ao lado do pódio
    private static final int FALLBACK_FLOOR_DEPTH = 4;
    private static final int ARENA_CLEAR_HEIGHT = 6;
    private static final int DISMANTLE_PARTICLE_POINTS = 16;
    private static final Block[] WALL_HEAD_BLOCKS = {Blocks.SKELETON_SKULL, Blocks.PLAYER_HEAD, Blocks.DRAGON_HEAD};
    private static final Block[] INNER_HEAD_BLOCKS = {Blocks.SKELETON_WALL_SKULL, Blocks.PLAYER_WALL_HEAD, Blocks.DRAGON_WALL_HEAD};
    private static final int HEAD_HASH_X = 7; //mistura das coordenadas que sorteia o tipo da cabeça de cada coluna
    private static final int HEAD_HASH_Z = 13;

    private static final double SHOCKWAVE_RADIUS = 24.0D;
    private static final double SHOCKWAVE_STRENGTH = 2.6D; //leva os jogadores ~16 blocos, até a muralha do santuário
    private static final double SHOCKWAVE_LIFT = 0.55D;

    private static final double FANG_SCAN_UP = 1.0D;
    private static final double FANG_SCAN_DOWN = 3.0D;

    private static final int PORTAL_SCAN_RADIUS = 4;
    private static final int PORTAL_SCAN_DEPTH = 8;
    private static final double CRYSTAL_REUSE_DISTANCE = 2.0D;

    public static final int CAPTIVE_ENDERMAN_COUNT = 3;
    public static final String CAPTIVE_TAG = "yma_pytu_captive";
    private static final double CAPTIVE_CLEANUP_RADIUS = 160.0D;
    private static final double ENDERMAN_SEARCH_RADIUS = 96.0D;
    private static final int ENDERMAN_SPAWN_TRIES = 10;
    private static final int ENDERMAN_SPAWN_MIN_RADIUS = 15;
    private static final int ENDERMAN_SPAWN_MAX_RADIUS = 35;
    private static final double EYE_TRAIL_RISE = 6.0D;
    private static final double EYE_TRAIL_STEP = 0.5D;

    /** Bloco onde o ovo do dragão ficava (topo do pilar de bedrock no centro do pódio). */
    public static BlockPos findEggPos(ServerLevel level) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, EndPodiumFeature.getLocation(BlockPos.ZERO));
    }

    /** Jogadores vivos (fora do modo espectador) até PLAYER_GATHER_RADIUS blocos do ponto dado. */
    public static List<ServerPlayer> findPlayersNear(ServerLevel level, BlockPos center) {
        List<ServerPlayer> result = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.isAlive()
                    && player.distanceToSqr(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D)
                    <= PLAYER_GATHER_RADIUS * PLAYER_GATHER_RADIUS) {
                result.add(player);
            }
        }
        return result;
    }

    /** Leva cada jogador para um anel ao redor do pódio, do mesmo lado de onde ele veio, olhando para o boss. */
    public static void teleportPlayersAround(ServerLevel level, List<ServerPlayer> players, BlockPos podiumTop, Entity boss) {
        for (ServerPlayer player : players) {
            double angle = Math.atan2(player.getZ() - podiumTop.getZ(), player.getX() - podiumTop.getX());
            int x = podiumTop.getX() + (int) Math.round(Math.cos(angle) * PLAYER_LANDING_RADIUS);
            int z = podiumTop.getZ() + (int) Math.round(Math.sin(angle) * PLAYER_LANDING_RADIUS);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (y <= level.getMinBuildHeight()) {
                y = podiumTop.getY();
            }
            double targetX = x + 0.5D;
            double targetZ = z + 0.5D;
            float yaw = (float) (Math.toDegrees(Math.atan2(boss.getZ() - targetZ, boss.getX() - targetX)) - 90.0D);
            level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0D, player.getZ(), 30, 0.5D, 1.0D, 0.5D, 0.2D);
            player.teleportTo(level, targetX, y, targetZ, yaw, 0.0F);
            level.sendParticles(ParticleTypes.PORTAL, targetX, y + 1.0D, targetZ, 30, 0.5D, 1.0D, 0.5D, 0.2D);
        }
    }

    /**
     * Monta a arena do último suspiro de uma vez só (usado como reserva; a cena do boss a monta em fatias).
     * O pódio e o portal de saída (raio PODIUM_CLEAR_RADIUS) e os pilares com seus cristais ficam intactos.
     * Devolve o Y do piso, necessário para desmontar a arena depois.
     */
    public static int buildDragonArena(ServerLevel level, BlockPos podiumTop) {
        int floorY = computeDragonArenaFloorY(level, podiumTop);
        for (int xOffset = -DRAGON_ARENA_RADIUS; xOffset <= DRAGON_ARENA_RADIUS; xOffset++) {
            buildDragonArenaSlice(level, podiumTop, floorY, xOffset);
        }
        finishDragonArena(level, podiumTop, floorY);
        return floorY;
    }

    /** Y do piso da arena, amostrado na altura da ilha principal ao lado do pódio. */
    public static int computeDragonArenaFloorY(ServerLevel level, BlockPos podiumTop) {
        int floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, podiumTop.getX() + ISLAND_SAMPLE_OFFSET, podiumTop.getZ()) - 1;
        if (floorY <= level.getMinBuildHeight()) {
            floorY = podiumTop.getY() - FALLBACK_FLOOR_DEPTH;
        }
        return floorY;
    }

    /**
     * Monta todas as colunas com o deslocamento X dado (de -RAIO a +RAIO): piso de tijolos do End, limpeza do ar
     * e o corpo da muralha (obsidiana chorona e netherrack). Fogo, cabeças e postes ficam para finishDragonArena.
     */
    public static void buildDragonArenaSlice(ServerLevel level, BlockPos podiumTop, int floorY, int xOffset) {
        BlockPos center = new BlockPos(podiumTop.getX(), floorY, podiumTop.getZ());
        int outerSq = DRAGON_ARENA_RADIUS * DRAGON_ARENA_RADIUS;
        int innerWallSq = (DRAGON_ARENA_RADIUS - 1) * (DRAGON_ARENA_RADIUS - 1);
        int clearSq = PODIUM_CLEAR_RADIUS * PODIUM_CLEAR_RADIUS;
        for (int z = -DRAGON_ARENA_RADIUS; z <= DRAGON_ARENA_RADIUS; z++) {
            int distSq = xOffset * xOffset + z * z;
            if (distSq <= clearSq || distSq > outerSq) {
                continue;
            }
            BlockPos floorPos = center.offset(xOffset, 0, z);
            if (columnTouchesPillar(level, floorPos)) {
                continue;
            }
            setUnlessPillar(level, floorPos, Blocks.END_STONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= ARENA_CLEAR_HEIGHT; y++) {
                setUnlessPillar(level, floorPos.above(y), Blocks.AIR.defaultBlockState());
            }
            if (distSq > innerWallSq) {
                for (int y = 1; y <= WALL_HEIGHT; y++) {
                    setUnlessPillar(level, floorPos.above(y), Blocks.CRYING_OBSIDIAN.defaultBlockState());
                }
                setUnlessPillar(level, floorPos.above(WALL_HEIGHT + 1), Blocks.NETHERRACK.defaultBlockState());
            }
        }
    }

    /**
     * Arremata a arena: no topo da muralha alterna cabeça (coluna par) e fogo (coluna ímpar); na face interna,
     * de duas em duas colunas, uma cabeça de parede acima da altura do jogador; e os postes com cabeças de dragão.
     * <p>
     * A cabeça de parede fica no bloco floorY + WALL_HEIGHT; o jogador ocupa floorY+1 até floorY+2,8, então o
     * bloco dela começa acima da cabeça dele. WallSkullBlock tem forma de 8x8x8 (y 4..12 do bloco, encostada
     * na parede), logo não atrapalha andar nem correr; só tocaria num salto colado à parede.
     */
    public static void finishDragonArena(ServerLevel level, BlockPos podiumTop, int floorY) {
        BlockPos center = new BlockPos(podiumTop.getX(), floorY, podiumTop.getZ());
        int outerSq = DRAGON_ARENA_RADIUS * DRAGON_ARENA_RADIUS;
        int innerWallSq = (DRAGON_ARENA_RADIUS - 1) * (DRAGON_ARENA_RADIUS - 1);
        int clearSq = PODIUM_CLEAR_RADIUS * PODIUM_CLEAR_RADIUS;
        for (int x = -DRAGON_ARENA_RADIUS; x <= DRAGON_ARENA_RADIUS; x++) {
            for (int z = -DRAGON_ARENA_RADIUS; z <= DRAGON_ARENA_RADIUS; z++) {
                int distSq = x * x + z * z;
                if (distSq <= innerWallSq || distSq > outerSq) {
                    continue;
                }
                BlockPos floorPos = center.offset(x, 0, z);
                if (columnTouchesPillar(level, floorPos)) {
                    continue;
                }
                int headIndex = Math.floorMod(x * HEAD_HASH_X + z * HEAD_HASH_Z, WALL_HEAD_BLOCKS.length);
                if (((x + z) & 1) == 0) {
                    placeHead(level, floorPos.above(WALL_HEIGHT + 2), WALL_HEAD_BLOCKS[headIndex], x, z);
                } else {
                    setUnlessPillar(level, floorPos.above(WALL_HEIGHT + 2), Blocks.FIRE.defaultBlockState());
                    placeInnerWallHead(level, floorPos.above(WALL_HEIGHT), INNER_HEAD_BLOCKS[headIndex], x, z);
                }
            }
        }

        for (int i = 0; i < ARENA_POST_COUNT; i++) {
            double angle = 2.0D * Math.PI * i / ARENA_POST_COUNT;
            int x = (int) Math.round(Math.cos(angle) * ARENA_POST_RADIUS);
            int z = (int) Math.round(Math.sin(angle) * ARENA_POST_RADIUS);
            BlockPos base = center.offset(x, 0, z);
            if (columnTouchesPillar(level, base)) {
                continue;
            }
            level.setBlock(base.above(1), Blocks.END_STONE_BRICK_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(2), Blocks.END_STONE_BRICK_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
            placeHead(level, base.above(3), Blocks.DRAGON_HEAD, x, z);
        }
    }

    /**
     * Desmonta a arena: o piso volta a ser pedra do End (a ilha continua sólida) e muralha, fogo, cabeças e postes viram ar.
     * Só troca blocos que ainda são da arena; não toca no pódio nem nos pilares.
     */
    public static void dismantleDragonArena(ServerLevel level, BlockPos podiumTop, int floorY) {
        BlockPos center = new BlockPos(podiumTop.getX(), floorY, podiumTop.getZ());
        int outerSq = DRAGON_ARENA_RADIUS * DRAGON_ARENA_RADIUS;
        int clearSq = PODIUM_CLEAR_RADIUS * PODIUM_CLEAR_RADIUS;
        for (int x = -DRAGON_ARENA_RADIUS; x <= DRAGON_ARENA_RADIUS; x++) {
            for (int z = -DRAGON_ARENA_RADIUS; z <= DRAGON_ARENA_RADIUS; z++) {
                int distSq = x * x + z * z;
                BlockPos floorPos = center.offset(x, 0, z);
                if (distSq <= clearSq || distSq > outerSq || !level.isLoaded(floorPos)) {
                    continue;
                }
                if (level.getBlockState(floorPos).is(Blocks.END_STONE_BRICKS)) {
                    level.setBlock(floorPos, Blocks.END_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int y = 1; y <= WALL_HEIGHT + 2; y++) {
                    BlockPos pos = floorPos.above(y);
                    if (isArenaDecoration(level.getBlockState(pos))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        for (int i = 0; i < DISMANTLE_PARTICLE_POINTS; i++) {
            double angle = 2.0D * Math.PI * i / DISMANTLE_PARTICLE_POINTS;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    center.getX() + 0.5D + Math.cos(angle) * (DRAGON_ARENA_RADIUS - 0.5D),
                    floorY + 2.0D,
                    center.getZ() + 0.5D + Math.sin(angle) * (DRAGON_ARENA_RADIUS - 0.5D),
                    20, 0.5D, 1.0D, 0.5D, 0.1D);
        }
        level.playSound(null, center, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    private static boolean isArenaDecoration(BlockState state) {
        return state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.NETHERRACK) || state.is(Blocks.FIRE)
                || state.is(Blocks.END_STONE_BRICK_WALL) || state.is(Blocks.SKELETON_SKULL) || state.is(Blocks.PLAYER_HEAD)
                || state.is(Blocks.DRAGON_HEAD) || state.is(Blocks.DRAGON_WALL_HEAD)
                || state.is(Blocks.SKELETON_WALL_SKULL) || state.is(Blocks.PLAYER_WALL_HEAD);
    }

    /** True se a coluna do piso até a altura de limpeza contém obsidiana: é um pilar, a arena não entra ali. */
    private static boolean columnTouchesPillar(ServerLevel level, BlockPos floorPos) {
        for (int y = 0; y <= ARENA_CLEAR_HEIGHT; y++) {
            if (level.getBlockState(floorPos.above(y)).is(Blocks.OBSIDIAN)) {
                return true;
            }
        }
        return false;
    }

    /** Coloca o bloco, exceto sobre pedaços de pilar (obsidiana, bedrock, grades de ferro e o fogo do topo). */
    private static void setUnlessPillar(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState current = level.getBlockState(pos);
        if (current.is(Blocks.OBSIDIAN) || current.is(Blocks.BEDROCK) || current.is(Blocks.IRON_BARS) || current.is(Blocks.FIRE)) {
            return;
        }
        if (current != state) {
            level.setBlock(pos, state, state.is(Blocks.FIRE) ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
        }
    }

    /** Cabeça sem dono (caveira, jogador com a skin padrão do Steve ou dragão) virada para o centro da arena. */
    private static void placeHead(ServerLevel level, BlockPos pos, Block head, int offsetX, int offsetZ) {
        // SkullBlock.getStateForPlacement usa o yaw do jogador e a cabeça fica de frente para ele (oposta ao olhar);
        // para a cabeça olhar o centro, usa-se o yaw de quem olha do centro para fora.
        float yaw = (float) Math.toDegrees(Math.atan2(-offsetX, offsetZ));
        BlockState state = head.defaultBlockState()
                .setValue(SkullBlock.ROTATION, RotationSegment.convertToSegment(yaw));
        level.setBlock(pos, state, 3);
    }

    /**
     * Cabeça de parede no bloco de ar logo para dentro da muralha, virada para o centro. Só entra se o bloco
     * está vazio e o bloco de trás (a muralha) é obsidiana chorona.
     */
    private static void placeInnerWallHead(ServerLevel level, BlockPos wallPos, Block head, int offsetX, int offsetZ) {
        Direction inward = Math.abs(offsetX) >= Math.abs(offsetZ)
                ? (offsetX > 0 ? Direction.WEST : Direction.EAST)
                : (offsetZ > 0 ? Direction.NORTH : Direction.SOUTH);
        BlockPos pos = wallPos.relative(inward);
        if (level.getBlockState(pos).isAir() && level.getBlockState(wallPos).is(Blocks.CRYING_OBSIDIAN)) {
            level.setBlock(pos, head.defaultBlockState().setValue(WallSkullBlock.FACING, inward), 3);
        }
    }

    /** Troca o portal de saída por ar e devolve as posições removidas para a restauração posterior. */
    public static List<BlockPos> breakExitPortal(ServerLevel level, BlockPos podiumTop) {
        List<BlockPos> removed = new ArrayList<>();
        for (int x = -PORTAL_SCAN_RADIUS; x <= PORTAL_SCAN_RADIUS; x++) {
            for (int z = -PORTAL_SCAN_RADIUS; z <= PORTAL_SCAN_RADIUS; z++) {
                for (int y = -PORTAL_SCAN_DEPTH; y <= 0; y++) {
                    BlockPos pos = podiumTop.offset(x, y, z);
                    if (level.getBlockState(pos).is(Blocks.END_PORTAL)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        removed.add(pos);
                    }
                }
            }
        }
        return removed;
    }

    public static void restoreExitPortal(ServerLevel level, List<BlockPos> positions) {
        for (BlockPos pos : positions) {
            level.setBlock(pos, Blocks.END_PORTAL.defaultBlockState(), 3);
        }
    }

    /** Renasce um Cristal do Fim no topo de cada pilar, com o raio apontando para o boss. */
    public static void respawnCrystals(ServerLevel level, BlockPos beamTarget) {
        for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(level)) {
            BlockPos top = new BlockPos(spike.getCenterX(), spike.getHeight(), spike.getCenterZ());
            if (!level.getBlockState(top).is(Blocks.BEDROCK)) {
                level.setBlock(top, Blocks.BEDROCK.defaultBlockState(), 3);
            }
            BlockPos crystalPos = top.above();
            AABB nearTop = new AABB(crystalPos).inflate(CRYSTAL_REUSE_DISTANCE);
            if (level.getEntitiesOfClass(EndCrystal.class, nearTop).isEmpty()) {
                EndCrystal crystal = new EndCrystal(level, top.getX() + 0.5D, top.getY() + 1.0D, top.getZ() + 0.5D);
                crystal.setShowBottom(true);
                crystal.setBeamTarget(beamTarget);
                level.addFreshEntity(crystal);
            }
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(top.getX() + 0.5D, top.getY() + 1.0D, top.getZ() + 0.5D);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
        }
    }

    /** Todos os Cristais do Fim ao redor do pódio (pilares + qualquer um solto pela arena). */
    public static List<EndCrystal> findCrystals(ServerLevel level, BlockPos podiumTop) {
        AABB area = new AABB(podiumTop).inflate(CRYSTAL_SEARCH_HORIZONTAL, CRYSTAL_SEARCH_VERTICAL, CRYSTAL_SEARCH_HORIZONTAL);
        return level.getEntitiesOfClass(EndCrystal.class, area, EndCrystal::isAlive);
    }

    /** Envia título e subtítulo para os jogadores até MESSAGE_RADIUS blocos do centro. */
    public static void sendTitle(ServerLevel level, BlockPos center, Component title, Component subtitle) {
        for (ServerPlayer player : playersWithin(level, center)) {
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        }
    }

    public static void sendChat(ServerLevel level, BlockPos center, Component message) {
        for (ServerPlayer player : playersWithin(level, center)) {
            player.sendSystemMessage(message);
        }
    }

    /** Mensagem para os jogadores até MESSAGE_RADIUS blocos da posição do boss. */
    public static void sendChatNear(ServerLevel level, Entity boss, Component message) {
        sendChat(level, boss.blockPosition(), message);
    }

    /** Onda de choque: arremessa os jogadores próximos para longe do boss, sem dano. */
    public static void shockwavePush(ServerLevel level, Entity boss) {
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(boss) > SHOCKWAVE_RADIUS * SHOCKWAVE_RADIUS) {
                continue;
            }
            Vec3 away = new Vec3(player.getX() - boss.getX(), 0.0D, player.getZ() - boss.getZ());
            if (away.lengthSqr() < 1.0E-4D) {
                away = new Vec3(boss.getLookAngle().x, 0.0D, boss.getLookAngle().z);
            }
            Vec3 dir = away.normalize();
            player.setDeltaMovement(dir.x * SHOCKWAVE_STRENGTH, SHOCKWAVE_LIFT, dir.z * SHOCKWAVE_STRENGTH);
            player.hurtMarked = true; //força o envio da velocidade ao cliente
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, boss.getX(), boss.getY() + 1.5D, boss.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.getX(), boss.getY() + 1.5D, boss.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0F, 1.0F);
    }

    /**
     * Anel de Presas do Invocador ao redor do dono. Busca o chão como o Evoker (createSpellEntity): desce da altura
     * do dono + 1 até 3 blocos abaixo, procurando um bloco de topo firme; sem chão, a presa é pulada.
     * O dono é o próprio boss, então as presas não o machucam.
     */
    public static void spawnFangRing(ServerLevel level, LivingEntity owner, double radius, int count, int warmupDelay) {
        double maxY = owner.getY() + FANG_SCAN_UP;
        double minY = owner.getY() - FANG_SCAN_DOWN;
        for (int i = 0; i < count; i++) {
            double angle = i * 2.0D * Math.PI / count;
            double x = owner.getX() + Math.cos(angle) * radius;
            double z = owner.getZ() + Math.sin(angle) * radius;
            BlockPos pos = BlockPos.containing(x, maxY, z);
            boolean foundGround = false;
            double groundHeight = 0.0D;
            do {
                BlockPos below = pos.below();
                if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                    if (!level.isEmptyBlock(pos)) {
                        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
                        if (!shape.isEmpty()) {
                            groundHeight = shape.max(Direction.Axis.Y);
                        }
                    }
                    foundGround = true;
                    break;
                }
                pos = pos.below();
            } while (pos.getY() >= Mth.floor(minY) - 1);
            if (foundGround) {
                float yRot = (float) Math.toDegrees(angle); //de frente para fora
                level.addFreshEntity(new EvokerFangs(level, x, pos.getY() + groundHeight, z, yRot, warmupDelay, owner));
                level.gameEvent(GameEvent.ENTITY_PLACE, new Vec3(x, pos.getY() + groundHeight, z), GameEvent.Context.of(owner));
            }
        }
    }

    public static void playTeleportEffects(ServerLevel level, double x, double y, double z) {
        level.sendParticles(ParticleTypes.PORTAL, x, y + 1.5D, z, 60, 1.0D, 1.5D, 1.0D, 0.3D);
        level.playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    /** Endermen vivos até ENDERMAN_SEARCH_RADIUS blocos do pódio. */
    public static List<EnderMan> findEndermen(ServerLevel level, BlockPos podiumTop) {
        AABB area = new AABB(podiumTop).inflate(ENDERMAN_SEARCH_RADIUS);
        return level.getEntitiesOfClass(EnderMan.class, area, EnderMan::isAlive);
    }

    /** Endermen cativos vivos (marcados com CAPTIVE_TAG) até ENDERMAN_SEARCH_RADIUS blocos do pódio. */
    public static List<EnderMan> findCaptiveEndermen(ServerLevel level, BlockPos podiumTop) {
        return findEndermen(level, podiumTop).stream().filter(e -> e.getTags().contains(CAPTIVE_TAG)).toList();
    }

    /** Cria CAPTIVE_ENDERMAN_COUNT Endermen cativos parados no chão da arena (raio 15..35), virados para o pódio. */
    public static void spawnCaptiveEndermen(ServerLevel level, BlockPos podiumTop) {
        for (int i = 0; i < CAPTIVE_ENDERMAN_COUNT; i++) {
            for (int tries = 0; tries < ENDERMAN_SPAWN_TRIES; tries++) {
                double angle = level.random.nextDouble() * 2.0D * Math.PI;
                double radius = ENDERMAN_SPAWN_MIN_RADIUS + level.random.nextDouble() * (ENDERMAN_SPAWN_MAX_RADIUS - ENDERMAN_SPAWN_MIN_RADIUS);
                int x = podiumTop.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = podiumTop.getZ() + (int) Math.round(Math.sin(angle) * radius);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (y <= level.getMinBuildHeight()) {
                    continue;
                }
                EnderMan enderman = EntityType.ENDERMAN.create(level);
                if (enderman == null) {
                    continue;
                }
                float yaw = (float) (Math.toDegrees(Math.atan2(podiumTop.getZ() + 0.5D - (z + 0.5D), podiumTop.getX() + 0.5D - (x + 0.5D))) - 90.0D);
                enderman.moveTo(x + 0.5D, y, z + 0.5D, yaw, 0.0F);
                enderman.setYHeadRot(yaw);
                enderman.yBodyRot = yaw;
                enderman.finalizeSpawn(level, level.getCurrentDifficultyAt(enderman.blockPosition()), MobSpawnType.EVENT, null, null);
                enderman.setNoAi(true); //preso: não teleporta nem ataca
                enderman.setPersistenceRequired();
                enderman.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0D);
                enderman.setHealth(1.0F);
                enderman.addTag(CAPTIVE_TAG);
                level.addFreshEntity(enderman);
                break;
            }
        }
    }

    /** Remove os Endermen cativos que sobraram quando o último suspiro acaba. */
    public static void discardCaptiveEndermen(ServerLevel level, BlockPos podiumTop) {
        AABB area = new AABB(podiumTop).inflate(CAPTIVE_CLEANUP_RADIUS);
        for (EnderMan enderman : level.getEntitiesOfClass(EnderMan.class, area, e -> e.getTags().contains(CAPTIVE_TAG))) {
            enderman.discard();
        }
    }

    /** Um Enderman sorteado implora ajuda aos jogadores: fala no chat, grita e solta partículas do Fim. */
    public static void endermanPlea(ServerLevel level, BlockPos podiumTop) {
        List<EnderMan> endermen = findCaptiveEndermen(level, podiumTop);
        if (endermen.isEmpty()) {
            endermen = findEndermen(level, podiumTop);
        }
        if (endermen.isEmpty()) {
            return;
        }
        EnderMan enderman = endermen.get(level.random.nextInt(endermen.size()));
        sendChat(level, podiumTop, Component.literal("<Enderman> ").withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal("Nos salve desse tormento... utilize nossos olhos!").withStyle(ChatFormatting.AQUA)));
        level.playSound(null, enderman.getX(), enderman.getY(), enderman.getZ(), SoundEvents.ENDERMAN_AMBIENT, SoundSource.HOSTILE, 2.0F, 1.0F);
        level.sendParticles(ParticleTypes.PORTAL, enderman.getX(), enderman.getY() + 1.5D, enderman.getZ(), 40, 0.5D, 1.0D, 0.5D, 0.2D);
    }

    /** Rastro de END_ROD do jogador (subindo 6 blocos) até a cabeça do boss, com explosão de partículas no alvo. */
    public static void playEnderEyeEffect(ServerLevel level, Player player, Entity boss) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.0F);
        Vec3 start = player.getEyePosition();
        Vec3 apex = new Vec3(player.getX(), player.getY() + EYE_TRAIL_RISE, player.getZ());
        Vec3 target = new Vec3(boss.getX(), boss.getY() + boss.getBbHeight(), boss.getZ());
        sendTrail(level, start, apex);
        sendTrail(level, apex, target);
        level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.ENDER_EYE_DEATH, SoundSource.HOSTILE, 2.0F, 1.0F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.x, target.y - 0.5D, target.z, 60, 0.8D, 0.8D, 0.8D, 0.2D);
        level.sendParticles(ParticleTypes.END_ROD, target.x, target.y - 0.5D, target.z, 30, 0.8D, 0.8D, 0.8D, 0.1D);
    }

    private static void sendTrail(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        int points = Math.max(1, (int) Math.ceil(delta.length() / EYE_TRAIL_STEP));
        for (int i = 0; i <= points; i++) {
            Vec3 point = from.add(delta.scale((double) i / points));
            level.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static List<ServerPlayer> playersWithin(ServerLevel level, BlockPos center) {
        List<ServerPlayer> result = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D) <= MESSAGE_RADIUS * MESSAGE_RADIUS) {
                result.add(player);
            }
        }
        return result;
    }
}
