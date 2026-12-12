package dev.gigaherz.toolbelt.common;

import dev.gigaherz.toolbelt.BeltFinder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ItemContainerWrapper implements Container
{
    private final ItemStack heldItem;
    private final int actualSlots;
    private final BeltFinder.BeltGetter beltGetter;
    @Nullable
    private ItemContainerContents inv;
    private final List<ItemStack> cachedStacks = new ArrayList<>();

    public ItemContainerWrapper(@Nullable ItemContainerContents inventory, int actualSlots, ItemStack heldItem, BeltFinder.BeltGetter beltGetter)
    {
        this.heldItem = heldItem;
        this.inv = inventory;
        this.actualSlots = actualSlots;
        this.beltGetter = beltGetter;

        for (int i = 0; i < inventory.getSlots(); i++)
        {
            var optionalTemplate = inventory.getTemplateInSlot(i);
            var stack = optionalTemplate.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
            cachedStacks.add(stack);
        }
    }

    @Override
    public int getContainerSize()
    {
        return actualSlots;
    }

    @Override
    public boolean isEmpty()
    {
        return cachedStacks.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot)
    {
        if (slot >= cachedStacks.size()) return ItemStack.EMPTY;

        return cachedStacks.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count)
    {
        var existing = getItem(slot);

        if (count >= existing.getCount())
        {
            setItem(slot, ItemStack.EMPTY);
        }
        else
        {
            var remaining = existing.copy();
            existing = existing.split(count);
            setItem(slot, remaining);
        }

        return existing;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        if (inv == null)
            return ItemStack.EMPTY;

        var existing = getItem(slot);

        setItem(slot, ItemStack.EMPTY);

        return existing;
    }

    @Override
    public void setItem(int slot, ItemStack newStack)
    {
        if (slot >= actualSlots) throw new IndexOutOfBoundsException("slot");
        if (slot > cachedStacks.size() && !newStack.isEmpty())
        {
            while (cachedStacks.size() <= slot)
                cachedStacks.add(ItemStack.EMPTY);
            cachedStacks.set(slot, newStack);
        }

        int lastNonEmptySlot = -1;
        for(int i=0;i<cachedStacks.size();i++) {
            if (!cachedStacks.get(i).isEmpty())
                lastNonEmptySlot = i;
        }
        int filledSlots = lastNonEmptySlot+1;
        if (filledSlots > 0)
        {
            List<Optional<ItemStackTemplate>> newItems = cachedStacks.stream().limit(filledSlots)
                    .<Optional<ItemStackTemplate>>map(stack -> stack.isEmpty()
                            ? Optional.empty()
                            : Optional.of(ItemStackTemplate.fromNonEmptyStack(stack)))
                    .toList();
            var newInv = new ItemContainerContents(newItems);
            heldItem.set(DataComponents.CONTAINER, newInv);
        }
        else
        {
            heldItem.remove(DataComponents.CONTAINER);
        }
        beltGetter.setBelt(heldItem.copy());
    }

    @Override
    public int getMaxStackSize()
    {
        return 64;
    }

    @Override
    public void setChanged()
    {

    }

    @Override
    public boolean stillValid(Player player)
    {
        return inv != null;
    }

    @Override
    public void clearContent()
    {
        heldItem.remove(DataComponents.CONTAINER);
        cachedStacks.clear();
    }
}
