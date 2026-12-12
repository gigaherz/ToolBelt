package dev.gigaherz.toolbelt.integration;

import dev.gigaherz.toolbelt.ToolBelt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class SewingKitIntegration
{
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ToolBelt.MODID);
    public static DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SewingUpgradeRecipe>>
            SEWING_UGRADE_SERIALIZER = RECIPE_SERIALIZERS.register("sewing_upgrade", () -> new RecipeSerializer<>(SewingUpgradeRecipe.CODEC, SewingUpgradeRecipe.STREAM_CODEC));

    public static void init(IEventBus modEventBus)
    {
        RECIPE_SERIALIZERS.register(modEventBus);
    }
}
