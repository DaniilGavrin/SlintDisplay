package ru.bytewizard;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;

public final class DisplayNetwork {
    private DisplayNetwork() {}
    private static ResourceLocation key(String name){return ResourceLocation.fromNamespaceAndPath(slintdisplay.MODID,name);}
    public record Configure(BlockPos pos, ResourceLocation texture, int width, int height) implements CustomPacketPayload {
        public static final Type<Configure> TYPE = new Type<>(key("configure"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Configure> CODEC = StreamCodec.of(
            (buf,p) -> { buf.writeBlockPos(p.pos); buf.writeResourceLocation(p.texture); buf.writeVarInt(p.width); buf.writeVarInt(p.height); },
            buf -> new Configure(buf.readBlockPos(),buf.readResourceLocation(),buf.readVarInt(),buf.readVarInt()));
        @Override public Type<Configure> type() { return TYPE; }
    }
    public record Catalog(Map<ResourceLocation,String> entries) implements CustomPacketPayload {
        public static final Type<Catalog> TYPE=new Type<>(key("catalog"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Catalog> CODEC=StreamCodec.of((b,p)->{
            b.writeVarInt(p.entries.size());p.entries.forEach((id,h)->{b.writeResourceLocation(id);b.writeUtf(h,64);});
        },b->{int n=b.readVarInt();if(n<0||n>64)throw new IllegalArgumentException("Invalid catalog");Map<ResourceLocation,String> m=new TreeMap<>();for(int i=0;i<n;i++)m.put(b.readResourceLocation(),b.readUtf(64));return new Catalog(m);});
        @Override public Type<Catalog> type(){return TYPE;}
    }
    public record Refresh() implements CustomPacketPayload {
        public static final Type<Refresh> TYPE=new Type<>(key("refresh"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Refresh> CODEC=StreamCodec.of((b,p)->{},b->new Refresh());
        @Override public Type<Refresh> type(){return TYPE;}
    }
    public record Request(ResourceLocation id,String hash) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(key("request"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of((b,p)->{b.writeResourceLocation(p.id);b.writeUtf(p.hash,64);},b->new Request(b.readResourceLocation(),b.readUtf(64)));
        @Override public Type<Request> type(){return TYPE;}
    }
    public record Image(ResourceLocation id,String hash,byte[] png) implements CustomPacketPayload {
        public static final Type<Image> TYPE=new Type<>(key("image"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Image> CODEC=StreamCodec.of((b,p)->{b.writeResourceLocation(p.id);b.writeUtf(p.hash,64);b.writeByteArray(p.png);},b->new Image(b.readResourceLocation(),b.readUtf(64),b.readByteArray(DisplayAssets.LIMIT)));
        @Override public Type<Image> type(){return TYPE;}
    }
    public static java.util.function.Consumer<Catalog> catalogHandler=p->{};
    public static java.util.function.Consumer<Image> imageHandler=p->{};
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("3");
        registrar.playToServer(Configure.TYPE,Configure.CODEC,(p,ctx)->ctx.enqueueWork(()->{if(ctx.player() instanceof ServerPlayer player)DisplayGroups.apply(player,p);}));
        registrar.playToServer(Refresh.TYPE,Refresh.CODEC,(p,ctx)->ctx.enqueueWork(()->{if(ctx.player() instanceof ServerPlayer player)DisplayAssets.refresh(player);}));
        registrar.playToServer(Request.TYPE,Request.CODEC,(p,ctx)->ctx.enqueueWork(()->{if(ctx.player() instanceof ServerPlayer player)DisplayAssets.request(player,p.id,p.hash);}));
        registrar.playToClient(Catalog.TYPE,Catalog.CODEC,(p,ctx)->ctx.enqueueWork(()->catalogHandler.accept(p)));
        registrar.playToClient(Image.TYPE,Image.CODEC,(p,ctx)->ctx.enqueueWork(()->imageHandler.accept(p)));
    }
}
