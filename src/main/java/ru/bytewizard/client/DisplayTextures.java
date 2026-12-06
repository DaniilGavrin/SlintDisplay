package ru.bytewizard.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.bytewizard.DisplayAssets;
import ru.bytewizard.DisplayEntity;
import ru.bytewizard.DisplayNetwork;
import java.util.*;

final class DisplayTextures {
    private static final Map<ResourceLocation,String> catalog=new TreeMap<>();
    private static final Map<ResourceLocation,String> loaded=new HashMap<>();
    private static final Map<ResourceLocation,Long> pending=new HashMap<>();
    private static long lastRequest;
    static Set<ResourceLocation> names(){return Set.copyOf(catalog.keySet());}
    static void catalog(DisplayNetwork.Catalog packet){
        for(ResourceLocation id:new ArrayList<>(loaded.keySet())){
            if(!Objects.equals(loaded.get(id),packet.entries().get(id))){
                Minecraft.getInstance().getTextureManager().release(id);loaded.remove(id);
            }
        }
        catalog.clear();
        packet.entries().forEach((id,h)->{if(DisplayEntity.allowed(id)&&id.getPath().startsWith("textures/displays/generated/")&&h.matches("[0-9a-f]{64}"))catalog.put(id,h);});
        pending.clear();
    }
    static void image(DisplayNetwork.Image p){
        if(!Objects.equals(catalog.get(p.id()),p.hash())||!DisplayAssets.valid(p.png()))return;
        try{
            if(!DisplayAssets.hash(p.png()).equals(p.hash()))return;
            NativeImage img=NativeImage.read(new java.io.ByteArrayInputStream(p.png()));
            DynamicTexture texture=new DynamicTexture(img);
            texture.setFilter(true,false);
            Minecraft.getInstance().getTextureManager().register(p.id(),texture);
            loaded.put(p.id(),p.hash());pending.remove(p.id());
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("SlintDisplay").warn("Invalid display texture",e);}
    }
    static ResourceLocation resolve(ResourceLocation id){
        String hash=catalog.get(id);
        if(hash==null)return Minecraft.getInstance().getResourceManager().getResource(id).isPresent()?id:DisplayEntity.DEFAULT;
        if(hash.equals(loaded.get(id)))return id;
        long now=System.nanoTime();
        if(now-lastRequest>200_000_000L && now-pending.getOrDefault(id,0L)>3_000_000_000L){
            lastRequest=now;pending.put(id,now);PacketDistributor.sendToServer(new DisplayNetwork.Request(id,hash));
        }
        return DisplayEntity.DEFAULT;
    }
    static void clear(){
        for(ResourceLocation id:loaded.keySet())Minecraft.getInstance().getTextureManager().release(id);
        loaded.clear();catalog.clear();pending.clear();lastRequest=0;
    }
}
