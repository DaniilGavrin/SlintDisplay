package ru.bytewizard.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ru.bytewizard.DisplayEntity;
import ru.bytewizard.slintdisplay;

@EventBusSubscriber(modid=slintdisplay.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DisplayClient {
    @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        ru.bytewizard.DisplayNetwork.catalogHandler=DisplayTextures::catalog;
        ru.bytewizard.DisplayNetwork.imageHandler=DisplayTextures::image;
    }
    @SubscribeEvent public static void shaders(net.neoforged.neoforge.client.event.RegisterShadersEvent event) throws java.io.IOException {DisplayRenderType.register(event);}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(slintdisplay.DISPLAY_ENTITY.get(),DisplayRenderer::new);
    }
    @EventBusSubscriber(modid=slintdisplay.MODID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
    public static final class Interaction {
        @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){DisplayTextures.clear();}
        @SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event) {
            if (!event.getLevel().isClientSide || event.getHand()!=InteractionHand.MAIN_HAND
                || !event.getEntity().getMainHandItem().isEmpty() || event.getEntity().isShiftKeyDown()) return;
            if (event.getLevel().getBlockEntity(event.getPos()) instanceof DisplayEntity d) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                Minecraft.getInstance().setScreen(new DisplaySettings(d));
            }
        }
    }
}
