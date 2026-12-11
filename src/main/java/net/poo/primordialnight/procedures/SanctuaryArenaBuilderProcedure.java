package net.poo.primordialnight.procedures;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Builds the circular "Sanctuary of the First Night" arena (End Stone Bricks and Obsidian)
 * around the Totem activation point in The End, solving Danilo's "Open End" problem.
 * <p>
 * Team Decision (A2 & Yma-Pytu Creative Sheet Section 2.A):
 * When the player activates the Totem with the Dragon Egg in The End, this procedure constructs
 * the circular arena platform and border walls so neither the player nor Yma-Pytu falls into the void.
 * <p>
 * Responsible: Dev 4 & Dev 1
 * OOP Concepts: Single Responsibility Principle, static helper methods, named constants (no magic numbers).
 */
public class SanctuaryArenaBuilderProcedure {

    public static final int ARENA_RADIUS = 16;
    public static final int BORDER_WALL_HEIGHT = 3;
    private static final int DISMANTLE_PARTICLE_POINTS = 16;

    public static void buildCircularSanctuaryArena(ServerLevel serverLevel, BlockPos centerPos) {
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                int distSq = x * x + z * z;
                if (distSq <= ARENA_RADIUS * ARENA_RADIUS) {
                    BlockPos floorPos = centerPos.offset(x, 0, z);
                    serverLevel.setBlock(floorPos, Blocks.END_STONE_BRICKS.defaultBlockState(), 3);
                    for (int y = 1; y <= 6; y++) {
                        serverLevel.setBlock(floorPos.above(y), Blocks.AIR.defaultBlockState(), 3);
                    }
                    if (distSq > (ARENA_RADIUS - 1) * (ARENA_RADIUS - 1)) {
                        for (int y = 1; y <= BORDER_WALL_HEIGHT; y++) {
                            serverLevel.setBlock(floorPos.above(y), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
                        }
                    }
                }
            }
        }

    }

    /** Desmonta a arena original: só troca por ar o que ainda é tijolo do End / obsidiana chorona, preservando construções dos jogadores. */
    public static void dismantleCircularSanctuaryArena(ServerLevel serverLevel, BlockPos centerPos) {
        dismantleCircularSanctuaryArena(serverLevel, centerPos, null, 0);
    }

    /** Igual à versão simples, mas pula as colunas dentro do raio protegido (x/z) de protectedCenter, onde há blocos de outra arena. */
    public static void dismantleCircularSanctuaryArena(ServerLevel serverLevel, BlockPos centerPos, @Nullable BlockPos protectedCenter, int protectedRadius) {
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                int distSq = x * x + z * z;
                if (distSq > ARENA_RADIUS * ARENA_RADIUS) {
                    continue;
                }
                BlockPos floorPos = centerPos.offset(x, 0, z);
                if (protectedCenter != null) {
                    int dx = floorPos.getX() - protectedCenter.getX();
                    int dz = floorPos.getZ() - protectedCenter.getZ();
                    if (dx * dx + dz * dz <= protectedRadius * protectedRadius) {
                        continue;
                    }
                }
                if (distSq > (ARENA_RADIUS - 1) * (ARENA_RADIUS - 1)) {
                    for (int y = 1; y <= BORDER_WALL_HEIGHT; y++) {
                        clearIfBlock(serverLevel, floorPos.above(y), Blocks.CRYING_OBSIDIAN);
                    }
                }
                clearIfBlock(serverLevel, floorPos, Blocks.END_STONE_BRICKS);
            }
        }
        for (int i = 0; i < DISMANTLE_PARTICLE_POINTS; i++) {
            double angle = 2.0D * Math.PI * i / DISMANTLE_PARTICLE_POINTS;
            serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    centerPos.getX() + 0.5D + Math.cos(angle) * (ARENA_RADIUS - 0.5D),
                    centerPos.getY() + 2.0D,
                    centerPos.getZ() + 0.5D + Math.sin(angle) * (ARENA_RADIUS - 0.5D),
                    20, 0.5D, 1.0D, 0.5D, 0.1D);
        }
        serverLevel.playSound(null, centerPos, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0F, 1.0F);
    }

    private static void clearIfBlock(ServerLevel serverLevel, BlockPos pos, Block expected) {
        if (serverLevel.getBlockState(pos).is(expected)) {
            serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}

