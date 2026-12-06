package ru.bytewizard.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.bytewizard.DisplayEntity;
import ru.bytewizard.DisplayNetwork;
import java.util.ArrayList;
import java.util.List;

final class DisplaySettings extends Screen {
    private final BlockPos pos;
    private final int originalWidth, originalHeight;
    private final List<ResourceLocation> images=new ArrayList<>();
    private int selected;
    private EditBox w,h;
    DisplaySettings(DisplayEntity d) {
        super(Component.translatable("slint_display.settings"));
        pos=d.getBlockPos(); originalWidth=d.width(); originalHeight=d.height();
        images.add(DisplayEntity.DEFAULT);
        DisplayTextures.names().stream().sorted().forEach(images::add);
        net.minecraft.client.Minecraft.getInstance().getResourceManager().listResources("textures/displays",DisplayEntity::allowed)
            .keySet().stream().sorted().filter(id -> !images.contains(id) && DisplayTextures.preferred(id).equals(id)).forEach(images::add);
        ResourceLocation current=DisplayTextures.preferred(d.texture());
        if (!images.contains(current)) images.add(current);
        selected=images.indexOf(current);
    }
    private Component imageLabel() {
        String path=images.get(selected).getPath();
        String name=path.substring(path.lastIndexOf('/')+1);
        boolean live=path.startsWith("textures/displays/generated/");
        return Component.literal((live ? "[Slint] " : "[PNG] ")+name);
    }
    @Override protected void init() {
        int x=width/2,y=height/2-75;
        addRenderableWidget(Button.builder(imageLabel(), b -> {selected=(selected+1)%images.size(); b.setMessage(imageLabel());})
            .bounds(x-105,y+25,210,20).build());
        w=new EditBox(font,x-105,y+65,95,20,Component.translatable("slint_display.width"));
        h=new EditBox(font,x+10,y+65,95,20,Component.translatable("slint_display.height"));
        for(EditBox box:List.of(w,h)) {box.setMaxLength(2);box.setFilter(s -> s.matches("[0-9]{0,2}"));addRenderableWidget(box);}
        w.setValue(Integer.toString(originalWidth));h.setValue(Integer.toString(originalHeight));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            try {
                int a=Integer.parseInt(w.getValue()), c=Integer.parseInt(h.getValue());
                if(a<1 || c<1 || a>DisplayEntity.MAX_SIDE || c>DisplayEntity.MAX_SIDE) return;
                PacketDistributor.sendToServer(new DisplayNetwork.Configure(pos,images.get(selected),a,c));
                onClose();
            } catch(NumberFormatException ignored) {}
        }).bounds(x-105,y+100,100,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),b->onClose()).bounds(x+5,y+100,100,20).build());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        super.render(g,mx,my,delta);
        int x=width/2,y=height/2-75;
        g.drawCenteredString(font,title,x,y,0xffffff);
        g.drawString(font,Component.translatable("slint_display.width"),x-105,y+53,0xffffff);
        g.drawString(font,Component.translatable("slint_display.height"),x+10,y+53,0xffffff);
        g.drawCenteredString(font,Component.translatable("slint_display.hint"),x,y+132,0xaaaaaa);
    }
    @Override public boolean isPauseScreen() {return false;}
}
