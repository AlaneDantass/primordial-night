package net.poo.primordialnight.item.custom;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Danilo's Idea: The Void Compass ("Eye of Pytu").
 * Guides the player in The End toward the Sanctuary coordinates where the
 * Totem of the First Night should be erected.
 *
 * Responsible: Dev 4
 * OOP Concepts:
 * - Inheritance: extends Item
 * - Polymorphism: @Override use()
 * - Encapsulation: the Sanctuary ground position is derived from the world seed at server start
 *
 * Reference Repository: boss-locator-main (BossCatalog.java / UnlockRequestPacket.java)
 */
public class EndCompassItem extends Item {

    public static BlockPos sanctuaryGroundPos = new BlockPos(0, 70, 120);
    private static final int COMPASS_COOLDOWN_TICKS = 20;

    public EndCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        ItemStack compassStack = player.getItemInHand(usedHand);

        if (level.isClientSide()) {
            return InteractionResultHolder.pass(compassStack);
        }

        if (!level.dimension().equals(Level.END)) {
            player.displayClientMessage(Component.literal("O Olho de Pytũ só desperta no The End!"), true);
            return InteractionResultHolder.fail(compassStack);
        }
        player.displayClientMessage(Component.literal("Santuário de Pytũ em X: %d,Y: %d,Z: %d".formatted(sanctuaryGroundPos.getX(), sanctuaryGroundPos.getY(), sanctuaryGroundPos.getZ())), true);

        player.getCooldowns().addCooldown(this, COMPASS_COOLDOWN_TICKS);
        return InteractionResultHolder.sidedSuccess(compassStack, level.isClientSide());

    }
}
