package dev.gigaherz.toolbelt.common;

import dev.gigaherz.toolbelt.belt.ToolBeltItem;
import dev.gigaherz.toolbelt.slot.BeltSlotMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class Screens
{
    public static void openBeltScreen(ServerPlayer player, int slot)
    {
        final ItemStack heldItem = player.getInventory().getItem(slot).copy();
        if (heldItem.getCount() > 0 && heldItem.getItem() instanceof ToolBeltItem)
        {
            player.openMenu(new SimpleMenuProvider(
                    (i, playerInventory, _) -> new BeltContainer(i, playerInventory, slot, heldItem),
                    heldItem.getHoverName()
            ) {
                @Override
                public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
                {
                    buffer.writeVarInt(slot);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, heldItem);
                }
            });
        }
    }

    public static void openSlotScreen(Player player)
    {
        player.openMenu(new SimpleMenuProvider(
                (i, playerInventory, playerEntity) -> new BeltSlotMenu(i, playerInventory),
                Component.translatable("container.crafting")
        ));
    }
}
