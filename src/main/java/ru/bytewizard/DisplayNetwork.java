package ru.bytewizard;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class DisplayNetwork {
    private DisplayNetwork() {}
    public record Configure(BlockPos pos, ResourceLocation texture, int width, int height) implements CustomPacketPayload {
        public static final Type<Configure> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(slintdisplay.MODID,"configure"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Configure> CODEC = StreamCodec.of(
            (buf,p) -> { buf.writeBlockPos(p.pos); buf.writeResourceLocation(p.texture); buf.writeVarInt(p.width); buf.writeVarInt(p.height); },
            buf -> new Configure(buf.readBlockPos(),buf.readResourceLocation(),buf.readVarInt(),buf.readVarInt()));
        @Override public Type<Configure> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Configure.TYPE,Configure.CODEC,(p,ctx) -> {
            ctx.enqueueWork(() -> { if(ctx.player() instanceof ServerPlayer player) DisplayGroups.apply(player,p); });
        });
    }
}
