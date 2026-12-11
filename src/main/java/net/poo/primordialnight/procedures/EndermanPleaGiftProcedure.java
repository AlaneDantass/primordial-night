package net.poo.primordialnight.procedures;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.poo.primordialnight.item.ModItems;

/**
 * Presente dos Endermans: na primeira saída do Fim após o Dragão cair, um Baú do Fim
 * surge ao lado do jogador com o kit do ritual e um livro com o apelo deles.
 */
public final class EndermanPleaGiftProcedure {

    private static final String GIFT_KEY = "primordialnight_end_gift_received";
    private static final int FRONT_DISTANCE = 2;
    private static final int RING_RADIUS = 3;
    private static final int PARTICLE_COUNT = 40;
    private static final long EGG_WINDOW_TICKS = 400L;
    private static final int EGG_SEARCH_RANGE = 3;

    // Fim da janela (em game time) em que o ovo recém-criado pelo Dragão é removido; -1 = sem janela
    private static long eggRemovalWindowEnd = -1L;

    private EndermanPleaGiftProcedure() {
    }

    // A morte do Dragão dura 200 ticks e o ovo surge no fim dela: abre uma janela para removê-lo
    public static void openEggRemovalWindow(ServerLevel level) {
        eggRemovalWindowEnd = level.getGameTime() + EGG_WINDOW_TICKS;
    }

    // Dentro da janela, apaga o Ovo do Dragão do pódio (ele vai no Baú do Fim do jogador)
    public static void removePodiumEgg(ServerLevel level) {
        if (level.dimension() != Level.END || level.getGameTime() > eggRemovalWindowEnd) {
            return;
        }
        BlockPos podium = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                EndPodiumFeature.getLocation(BlockPos.ZERO));
        if (!level.isLoaded(podium)) {
            return;
        }
        for (int dy = -EGG_SEARCH_RANGE; dy <= EGG_SEARCH_RANGE; dy++) {
            BlockPos pos = podium.above(dy);
            if (level.getBlockState(pos).is(Blocks.DRAGON_EGG)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5, PARTICLE_COUNT, 0.4, 0.4, 0.4, 0.2);
                level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    public static void giveGift(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIFT_KEY)) {
            return;
        }
        persisted.putBoolean(GIFT_KEY, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);

        if (player.level() instanceof ServerLevel level) {
            placeEnderChest(level, player);
        }
        giveItem(player, new ItemStack(Items.DRAGON_EGG));
        giveItem(player, new ItemStack(ModItems.END_COMPASS.get()));
        giveItem(player, new ItemStack(Items.PURPUR_PILLAR, 2));
        giveItem(player, new ItemStack(Items.END_STONE_BRICKS, 2));
        giveItem(player, createPleaBook());

        player.sendSystemMessage(Component.literal(
                "Um Baú do Fim surgiu ao seu lado. Os Endermans deixaram algo para você.")
                .withStyle(ChatFormatting.DARK_AQUA));
    }

    // Guarda no Baú do Fim; o que não couber vai para o inventário e, por fim, para o chão
    private static void giveItem(ServerPlayer player, ItemStack stack) {
        ItemStack remaining = player.getEnderChestInventory().addItem(stack);
        if (remaining.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(remaining)) {
            player.drop(remaining, false);
        }
    }

    private static ItemStack createPleaBook() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Um apelo do Fim");
        tag.putString("author", "Endermans");
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(
                "Nos livre desse tormento.\n\nSiga a Bússola do Vazio até a marca no chão do Fim. "
                        + "Erga o Totem sobre ela e toque-o com o Ovo do Dragão.\n\n— Endermans"))));
        tag.put("pages", pages);
        return book;
    }

    private static void placeEnderChest(ServerLevel level, ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos spot = findSpot(level, origin, player.getDirection());
        if (spot == null) {
            return;
        }
        Direction toPlayer = Direction.getNearest(origin.getX() - spot.getX(), 0, origin.getZ() - spot.getZ());
        level.setBlockAndUpdate(spot, Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, toPlayer));
        level.playSound(null, spot, SoundEvents.ENDER_CHEST_OPEN, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.PORTAL, spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5,
                PARTICLE_COUNT, 0.4, 0.4, 0.4, 0.3);
    }

    // Prioriza a frente do jogador, depois as outras direções e por fim o anel ao redor
    private static BlockPos findSpot(ServerLevel level, BlockPos origin, Direction facing) {
        BlockPos front = origin.relative(facing, FRONT_DISTANCE);
        if (isValidSpot(level, front)) {
            return front;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos candidate = origin.relative(direction, FRONT_DISTANCE);
            if (direction != facing && isValidSpot(level, candidate)) {
                return candidate;
            }
        }
        for (int dx = -RING_RADIUS; dx <= RING_RADIUS; dx++) {
            for (int dz = -RING_RADIUS; dz <= RING_RADIUS; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != RING_RADIUS) {
                    continue;
                }
                BlockPos candidate = origin.offset(dx, 0, dz);
                if (isValidSpot(level, candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static boolean isValidSpot(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockPos below = pos.below();
        return state.canBeReplaced() && state.getFluidState().isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }
}
