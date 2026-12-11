package net.poo.primordialnight.procedures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.poo.primordialnight.procedures.exceptions.InvalidTotemStructureException;

import java.util.Set;

/**
 * Validates and dismantles the T-shaped Ancestral Totem used to awaken Yma-Pytu.

 * Team Decision (A3 & Yma-Pytu Creative Sheet Section 2.B):
 * - Vertical Base (2 blocks high: topBlockPos and topBlockPos.below()):
 *   Accepts either Blocks.PURPUR_PILLAR or Blocks.CRYING_OBSIDIAN.
 * - Horizontal Arms (2 blocks on the left/right of topBlockPos along either X-axis or Z-axis):
 *   Requires Blocks.END_STONE_BRICKS.

 * Responsible: Dev 4
 * OOP Concepts:
 * - Encapsulation & Single Responsibility Principle (separates structure validation from ModEvents)
 * - Set<Block> lookup instead of long chains of '||' (GUIA_BOAS_PRATICAS_ROMHENRI.md Section 10 #3)
 */
public class TotemStructureValidator {

    private static final Set<Block> VALID_TOTEM_BASE_BLOCKS = Set.of(
            Blocks.PURPUR_PILLAR,
            Blocks.CRYING_OBSIDIAN
    );
    private static final Block VALID_TOTEM_ARM_BLOCK = Blocks.END_STONE_BRICKS;

    //! Leitura dos blocos do Totem com exceção personalizada (tratada com try/catch em ModEvents)
    /*Antes o validador só respondia true ou false, e o jogador não sabia o que estava errado no Totem.
    Agora ele lê bloco por bloco e, na primeira peça errada, lança a InvalidTotemStructureException com uma mensagem
    dizendo exatamente o que falta (a base ou os braços). Quem chama é obrigado pelo compilador a tratar o erro,
    porque ela herda de Exception: o ModEvents captura a exceção e mostra a mensagem na tela do jogador.*/
    public static void validateTotemStructure(Level level, BlockPos topCenterPos) throws InvalidTotemStructureException {
        if (!isBaseBlock(level, topCenterPos) || !isBaseBlock(level, topCenterPos.below())) {
            throw new InvalidTotemStructureException(
                    "A base do Totem precisa de 2 blocos de Purpur Pillar ou Crying Obsidian, um em cima do outro.");
        }

        boolean hasArmsOnXAxis = isArmBlock(level, topCenterPos.east()) && isArmBlock(level, topCenterPos.west());
        boolean hasArmsOnZAxis = isArmBlock(level, topCenterPos.north()) && isArmBlock(level, topCenterPos.south());

        if (!hasArmsOnXAxis && !hasArmsOnZAxis) {
            throw new InvalidTotemStructureException(
                    "Faltam os braços do Totem: coloque End Stone Bricks dos dois lados do bloco do topo.");
        }
    }

    /**
     * Checks whether the clicked block is the top-center of a valid T-shaped Totem.
     */
    public static boolean isValidTotemStructure(Level level, BlockPos topCenterPos) {
        try {
            validateTotemStructure(level, topCenterPos);
            return true;
        } catch (InvalidTotemStructureException exception) {
            return false;
        }
    }

    /**
     * Removes the 4 blocks of the T-shaped Totem when the Dragon Egg awakens the Boss.
     */
    public static void dismantleTotemStructure(Level level, BlockPos topCenterPos) {
        if (level.isClientSide())
            return;
        level.destroyBlock(topCenterPos, false);
        level.destroyBlock(topCenterPos.below(), false);
        if (isArmBlock(level, topCenterPos.east())) {
            level.destroyBlock(topCenterPos.east(), false);
            level.destroyBlock(topCenterPos.west(), false);
        }
        else  {
            level.destroyBlock(topCenterPos.north(), false);
            level.destroyBlock(topCenterPos.south(), false);
        }
    }

    private static boolean isBaseBlock(Level level, BlockPos pos) {
        return VALID_TOTEM_BASE_BLOCKS.contains(level.getBlockState(pos).getBlock());
    }

    private static boolean isArmBlock(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(VALID_TOTEM_ARM_BLOCK);
    }
}

