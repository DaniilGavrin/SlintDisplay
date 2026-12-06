package ru.bytewizard.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import java.io.IOException;
import java.util.function.Function;
import net.minecraft.Util;

public final class DisplayRenderType extends RenderType {
    private static ShaderInstance shader;
    private DisplayRenderType(String name,VertexFormat format,VertexFormat.Mode mode,int size,boolean crumbling,boolean sort,Runnable setup,Runnable clear){super(name,format,mode,size,crumbling,sort,setup,clear);}
    static void register(RegisterShadersEvent event)throws IOException{
        event.registerShader(new ShaderInstance(event.getResourceProvider(),ResourceLocation.fromNamespaceAndPath("slint_display","display"),DefaultVertexFormat.POSITION_TEX),s->shader=s);
    }
    private static final Function<ResourceLocation,RenderType> TYPES=Util.memoize(id->create("slint_display",DefaultVertexFormat.POSITION_TEX,VertexFormat.Mode.QUADS,256,false,false,
        CompositeState.builder().setShaderState(new ShaderStateShard(()->shader))
        .setTextureState(new TextureStateShard(id,true,false)).setTransparencyState(NO_TRANSPARENCY)
        .setCullState(NO_CULL).setLightmapState(NO_LIGHTMAP).createCompositeState(false)));
    static RenderType screen(ResourceLocation id){return TYPES.apply(id);}
}
