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
    private static final Map<ResourceLocation,Size> dimensions=new HashMap<>();
    record Size(int width,int height) {}
    static boolean live(ResourceLocation id){return id.getPath().startsWith("textures/displays/generated/");}
    static boolean ready(ResourceLocation id){return live(id) ? loaded.containsKey(id) : Minecraft.getInstance().getResourceManager().getResource(id).isPresent();}
    static boolean current(ResourceLocation id){return catalog.containsKey(id) && Objects.equals(catalog.get(id),loaded.get(id));}
    static void refreshResources(){dimensions.keySet().removeIf(id->!live(id));}
    static Size size(ResourceLocation id){
        if(live(id))return dimensions.get(id);
        if(dimensions.containsKey(id))return dimensions.get(id);
        try{
            var resource=Minecraft.getInstance().getResourceManager().getResource(id);
            if(resource.isEmpty())return null;
            try(var in=new java.io.DataInputStream(resource.get().open())){
                if(in.readLong()!=0x89504e470d0a1a0aL || in.readInt()!=13 || in.readInt()!=0x49484452)return null;
                int w=in.readInt(),h=in.readInt();
                if(w<=0||h<=0)return null;
                Size result=new Size(w,h);dimensions.put(id,result);return result;
            }
        }catch(java.io.IOException e){return null;}
    }
    static Set<ResourceLocation> names(){return Set.copyOf(catalog.keySet());}
    // Prefer a live source over the original bundled PNG of the same name.
    // Existing screens configured before live export was added need no manual migration.
    static ResourceLocation preferred(ResourceLocation id){
        if(!id.getNamespace().equals("slint_display"))return id;
        String path=id.getPath();
        String prefix="textures/displays/";
        if(path.startsWith(prefix)){
            String name=path.substring(prefix.length());
            if(!name.startsWith("generated/") && name.endsWith(".png") && DisplayEntity.validAssetName(name.substring(0,name.length()-4))){
                ResourceLocation live=ResourceLocation.fromNamespaceAndPath(id.getNamespace(),prefix+"generated/"+name);
                if(catalog.containsKey(live))return live;
            }
        }
        return id;
    }
    static void catalog(DisplayNetwork.Catalog packet){
        for(ResourceLocation id:new ArrayList<>(loaded.keySet())){
            if(!packet.entries().containsKey(id)){
                Minecraft.getInstance().getTextureManager().release(id);loaded.remove(id);dimensions.remove(id);
            }
        }
        catalog.clear();
        packet.entries().forEach((id,h)->{if(DisplayEntity.allowed(id)&&id.getPath().startsWith("textures/displays/generated/")&&h.matches("[0-9a-f]{64}"))catalog.put(id,h);});
        pending.clear();
        org.slf4j.LoggerFactory.getLogger("SlintDisplay").info("Received display catalog: {}",catalog);
    }
    static void image(DisplayNetwork.Image p){
        if(!Objects.equals(catalog.get(p.id()),p.hash())||!DisplayAssets.valid(p.png()))return;
        try{
            if(!DisplayAssets.hash(p.png()).equals(p.hash()))return;
            NativeImage img=NativeImage.read(new java.io.ByteArrayInputStream(p.png()));
            Size size=new Size(img.getWidth(),img.getHeight());
            DynamicTexture texture=new DynamicTexture(img);
            texture.setFilter(true,false);
            Minecraft.getInstance().getTextureManager().register(p.id(),texture);
            loaded.put(p.id(),p.hash());dimensions.put(p.id(),size);pending.remove(p.id());
            org.slf4j.LoggerFactory.getLogger("SlintDisplay").info("Applied texture {} SHA-256 {}",p.id(),p.hash());
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("SlintDisplay").warn("Invalid display texture",e);}
    }
    static ResourceLocation resolve(ResourceLocation id){
        id=preferred(id);
        String hash=catalog.get(id);
        if(hash==null)return Minecraft.getInstance().getResourceManager().getResource(id).isPresent()?id:DisplayEntity.DEFAULT;
        if(hash.equals(loaded.get(id)))return id;
        long now=System.nanoTime();
        if(now-lastRequest>200_000_000L && now-pending.getOrDefault(id,0L)>3_000_000_000L){
            lastRequest=now;pending.put(id,now);PacketDistributor.sendToServer(new DisplayNetwork.Request(id,hash));
        }
        return loaded.containsKey(id)?id:DisplayEntity.DEFAULT;
    }
    static void clear(){
        for(ResourceLocation id:loaded.keySet())Minecraft.getInstance().getTextureManager().release(id);
        loaded.clear();catalog.clear();pending.clear();dimensions.clear();lastRequest=0;
    }
}
