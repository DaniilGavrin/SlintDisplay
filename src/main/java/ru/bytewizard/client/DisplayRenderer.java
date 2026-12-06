package ru.bytewizard.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import ru.bytewizard.DisplayBlock;
import ru.bytewizard.DisplayEntity;

public final class DisplayRenderer implements BlockEntityRenderer<DisplayEntity> {
    public DisplayRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public void render(DisplayEntity d, float partialTick, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        Direction face=d.getBlockState().getValue(DisplayBlock.FACING);
        Direction right=face.getCounterClockWise();
        ResourceLocation texture=d.texture();
        // Keep a visible fallback for clients missing a resource-pack image.
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) texture=DisplayEntity.DEFAULT;
        VertexConsumer v=buffers.getBuffer(RenderType.text(texture));
        Matrix4f m=stack.last().pose();
        float u0=(float)d.column()/d.width(), u1=(float)(d.column()+1)/d.width();
        float v0=(float)d.row()/d.height(), v1=(float)(d.row()+1)/d.height();
        // Front is 3/16 thick, no internal borders. Offset slightly to avoid z-fighting.
        float cx=.5f-face.getStepX()*.3115f, cz=.5f-face.getStepZ()*.3115f;
        float leftX=cx-right.getStepX()*.5f, leftZ=cz-right.getStepZ()*.5f;
        float rightX=cx+right.getStepX()*.5f, rightZ=cz+right.getStepZ()*.5f;
        vertex(v,m,leftX,1,leftZ,u0,v0);
        vertex(v,m,leftX,0,leftZ,u0,v1);
        vertex(v,m,rightX,0,rightZ,u1,v1);
        vertex(v,m,rightX,1,rightZ,u1,v0);
    }
    private static void vertex(VertexConsumer v, Matrix4f m,float x,float y,float z,float u,float t) {
        v.addVertex(m,x,y,z).setColor(255,255,255,255).setUv(u,t).setLight(LightTexture.FULL_BRIGHT);
    }
}
