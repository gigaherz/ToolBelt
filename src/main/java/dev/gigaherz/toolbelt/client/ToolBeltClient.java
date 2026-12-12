package dev.gigaherz.toolbelt.client;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.MapCodec;
import dev.gigaherz.toolbelt.BeltFinder;
import dev.gigaherz.toolbelt.ConfigData;
import dev.gigaherz.toolbelt.ToolBelt;
import dev.gigaherz.toolbelt.common.BeltScreen;
import dev.gigaherz.toolbelt.network.OpenBeltSlotInventory;
import dev.gigaherz.toolbelt.slot.BeltSlotScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDLMouse;

import java.util.function.Function;

@Mod(value=ToolBelt.MODID, dist =Dist.CLIENT)
public class ToolBeltClient
{
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(ToolBelt.MODID);
    private static final DeferredRegister<MapCodec<? extends ConditionalItemModelProperty>>
            CONDITIONAL_ITEM_MODEL_PROPERTY_TYPES = DeferredRegister.create(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, ToolBelt.MODID);

    static {
        SCREENS.registerScreen(ToolBelt.BELT_MENU, BeltScreen::new);
        SCREENS.registerScreen(ToolBelt.BELT_SLOT_MENU, BeltSlotScreen::new);
        CONDITIONAL_ITEM_MODEL_PROPERTY_TYPES.register("has_custom_color", () -> HasCustomColor.CODEC);
    }

    public ToolBeltClient(ModContainer container, IEventBus modEventBus)
    {
        SCREENS.register(modEventBus);
        CONDITIONAL_ITEM_MODEL_PROPERTY_TYPES.register(modEventBus);

        modEventBus.addListener(this::initKeybinds);
        modEventBus.addListener(this::registerLayer);
        modEventBus.addListener(this::addLayers);
        modEventBus.addListener(this::renderStateModifiers);

        NeoForge.EVENT_BUS.addListener(this::handleKeys);
        NeoForge.EVENT_BUS.addListener(this::updateInputEvent);

        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    public void initKeybinds(RegisterKeyMappingsEvent event)
    {
        var category = new KeyMapping.Category(ToolBelt.location("toolbelt"));
        event.registerCategory(category);

        event.register(ToolBeltClient.OPEN_TOOL_MENU_KEYBIND =
                new KeyMapping("key.toolbelt.open", InputConstants.KEY_R, category));

        event.register(ToolBeltClient.CYCLE_TOOL_MENU_LEFT_KEYBIND =
                new KeyMapping("key.toolbelt.cycle.left", InputConstants.UNKNOWN.getValue(), category));

        event.register(ToolBeltClient.CYCLE_TOOL_MENU_RIGHT_KEYBIND =
                new KeyMapping("key.toolbelt.cycle.right", InputConstants.UNKNOWN.getValue(), category));

        event.register(ToolBeltClient.OPEN_BELT_SLOT_KEYBIND =
                new KeyMapping("key.toolbelt.slot", InputConstants.KEY_V, category));
    }

    public void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event)
    {
        event.registerLayerDefinition(ToolBeltClient.BELT_LAYER, ToolBeltLayer.BeltModel::createBodyLayer);
        event.registerLayerDefinition(ToolBeltClient.BUCKLE_LAYER, ToolBeltLayer.BeltModel::createBuckleLayer);
    }

    public void addLayers(EntityRenderersEvent.AddLayers event)
    {
        for(var skin : event.getSkins())
        {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null)
                renderer.addLayer(new ToolBeltLayer<>(renderer));
        }

        addLayerToHumanoid(event, EntityTypes.MANNEQUIN, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.ARMOR_STAND, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.ZOMBIE, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.HUSK, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.DROWNED, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.SKELETON, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.STRAY, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.BOGGED, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.PARCHED, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.WITHER_SKELETON, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.ZOMBIE_VILLAGER, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.PIGLIN, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.PIGLIN_BRUTE, ToolBeltLayer::new);
        addLayerToHumanoid(event, EntityTypes.ZOMBIFIED_PIGLIN, ToolBeltLayer::new);

        // NOT COMPATIBLE: not HumanoidModel
        //addLayerToHumanoid(event, EntityType.WITCH, ToolBeltLayer::new);
        //addLayerToHumanoid(event, EntityType.VILLAGER, ToolBeltLayer::new);
        //addLayerToHumanoid(event, EntityType.PILLAGER, ToolBeltLayer::new);
        //addLayerToHumanoid(event, EntityType.VINDICATOR, ToolBeltLayer::new);
        //addLayerToHumanoid(event, EntityType.ILLUSIONER, ToolBeltLayer::new);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <E extends LivingEntity, S extends HumanoidRenderState, M extends HumanoidModel<S>>
    void addLayerToHumanoid(EntityRenderersEvent.AddLayers event, EntityType<E> entityType, Function<LivingEntityRenderer<E, S, M>, ? extends RenderLayer<S, M>> factory)
    {
        EntityRenderer<E, S> renderer = event.getRenderer(entityType);
        if (renderer instanceof LivingEntityRenderer ler) ler.addLayer(factory.apply(ler));
    }

    private static final TypeToken<AvatarRenderer<?>> AVATAR_RENDERER = new TypeToken<>(){};

    private void renderStateModifiers(RegisterRenderStateModifiersEvent event)
    {
        event.registerEntityModifier(AVATAR_RENDERER, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(ArmorStandRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(ZombieRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(HuskRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(DrownedRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(SkeletonRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(StrayRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(BoggedRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(ParchedRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(WitherSkeletonRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(ZombieVillagerRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(PiglinRenderer.class, ToolBeltLayer::extractRenderState);
        event.registerEntityModifier(ZombifiedPiglinRenderer.class, ToolBeltLayer::extractRenderState);

        // NOT COMPATIBLE: not HumanoidModel or not HumanoidRenderState
        //event.registerEntityModifier(PillagerRenderer.class, ToolBeltLayer::extractRenderState);
        //event.registerEntityModifier(VindicatorRenderer.class, ToolBeltLayer::extractRenderState);
        //event.registerEntityModifier(IllusionerRenderer.class, ToolBeltLayer::extractRenderState);
        //event.registerEntityModifier(WitchRenderer.class, ToolBeltLayer::extractRenderState);
        //event.registerEntityModifier(VillagerRenderer.class, ToolBeltLayer::extractRenderState);
    }

    @Nullable public static KeyMapping OPEN_TOOL_MENU_KEYBIND;
    @Nullable public static KeyMapping CYCLE_TOOL_MENU_LEFT_KEYBIND;
    @Nullable public static KeyMapping CYCLE_TOOL_MENU_RIGHT_KEYBIND;
    @Nullable public static KeyMapping OPEN_BELT_SLOT_KEYBIND;

    public static void wipeOpen()
    {
        // Minecraft.getInstance().keyboardHandler.setSendRepeatsToGui(false);
        //noinspection StatementWithEmptyBody
        while (OPEN_TOOL_MENU_KEYBIND != null && OPEN_TOOL_MENU_KEYBIND.consumeClick())
        {
            // leave empty
        }
    }

    private boolean toolMenuKeyWasDown = false;

    public void handleKeys(ClientTickEvent.Pre ev)
    {
        Minecraft mc = Minecraft.getInstance();

        if (mc.gui.screen() == null)
        {
            boolean toolMenuKeyIsDown = OPEN_TOOL_MENU_KEYBIND != null && OPEN_TOOL_MENU_KEYBIND.isDown();
            if (toolMenuKeyIsDown && !toolMenuKeyWasDown)
            {
                while (OPEN_TOOL_MENU_KEYBIND != null && OPEN_TOOL_MENU_KEYBIND.consumeClick())
                {
                    if (mc.gui.screen() == null)
                    {
                        ItemStack inHand = mc.player.getMainHandItem();
                        if (ConfigData.isItemStackAllowed(inHand))
                        {
                            BeltFinder.findBelt(mc.player).ifPresent((getter) -> mc.gui.setScreen(new RadialMenuScreen(getter)));
                        }
                    }
                }
            }
            toolMenuKeyWasDown = toolMenuKeyIsDown;
        }
        else
        {
            toolMenuKeyWasDown = true;
        }

        if (ConfigData.customBeltSlotEnabled)
        {
            while (OPEN_BELT_SLOT_KEYBIND != null && OPEN_BELT_SLOT_KEYBIND.consumeClick())
            {
                if (mc.gui.screen() == null)
                {
                    ClientPacketDistributor.sendToServer(OpenBeltSlotInventory.INSTANCE);
                }
            }
        }
    }

    public void updateInputEvent(MovementInputUpdateEvent event)
    {
        if (Minecraft.getInstance().gui.screen() instanceof RadialMenuScreen)
        {
            Options settings = Minecraft.getInstance().options;
            var eInput = event.getInput();
            eInput.keyPresses = new Input(
                    isKeyDown0(settings.keyUp),
                    isKeyDown0(settings.keyDown),
                    isKeyDown0(settings.keyLeft),
                    isKeyDown0(settings.keyRight),
                    isKeyDown0(settings.keyJump),
                    isKeyDown0(settings.keyShift),
                    isKeyDown0(settings.keySprint)
            );
            eInput.moveVector = new Vec2(
                eInput.keyPresses.left() == eInput.keyPresses.right() ? 0.0F : (eInput.keyPresses.left() ? 1.0F : -1.0F),
                eInput.keyPresses.forward() == eInput.keyPresses.backward() ? 0.0F : (eInput.keyPresses.forward() ? 1.0F : -1.0F)
            );
            if (Minecraft.getInstance().player.isMovingSlowly())
            {
                float sneakingMovementFactor = (float)Minecraft.getInstance().player.getAttributeValue(Attributes.SNEAKING_SPEED);
                eInput.moveVector = eInput.moveVector.scale(sneakingMovementFactor);
            }
        }
    }

    public static boolean isMouseButtonDown(int button) {
        int buttonState = SDLMouse.SDL_GetMouseState(null, null);
        return ((buttonState >> button) & 1) != 0;
    }

    public static boolean isKeyDown0(KeyMapping keybind)
    {
        if (keybind.isUnbound())
            return false;

        return switch (keybind.getKey().getType())
        {
            case KEYBOARD -> InputConstants.isKeyDown(keybind.getKey().getValue());
            case MOUSE -> isMouseButtonDown(keybind.getKey().getValue());
            default -> keybind.isDown();
        };
    }

    public static boolean isKeyDown(KeyMapping keybind)
    {
        return isKeyDown0(keybind) && keybind.getKeyConflictContext().isActive() && keybind.getKeyModifier().isActive(keybind.getKeyConflictContext());
    }

    public static ModelLayerLocation BELT_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath("minecraft", "player"), "toolbelt_belt");
    public static ModelLayerLocation BUCKLE_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath("minecraft", "player"), "toolbelt_belt_buckle");
}
