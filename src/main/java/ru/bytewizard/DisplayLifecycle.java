package ru.bytewizard;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;

@EventBusSubscriber(modid=slintdisplay.MODID,bus=EventBusSubscriber.Bus.GAME)
public final class DisplayLifecycle {
    @SubscribeEvent public static void start(ServerStartedEvent event){DisplayAssets.start(event.getServer());}
    @SubscribeEvent public static void stop(ServerStoppingEvent event){DisplayAssets.stop(event.getServer());}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){if(event.getEntity() instanceof ServerPlayer p){DisplayAssets.catalog(p);DisplayAssets.diagnostics(p);}}
}
