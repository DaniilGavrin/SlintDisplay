package ru.bytewizard.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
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
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;

final class DisplaySettings extends Screen {
    private static final int BG=0xff0d131e, PANEL=0xff151e2c, LINE=0xff2a394d, FG=0xffedf2fa, MUTED=0xff9aaec5, ACCENT=0xff69b8ff;
    private static final int ROW=19;
    private final BlockPos pos;
    private int panelWidth,panelHeight;
    private ResourceLocation selected;
    private final List<ResourceLocation> assets=new ArrayList<>();
    private Set<ResourceLocation> knownLive=Set.of();
    private final Set<String> collapsed=new HashSet<>();
    private List<Entry> rows=List.of();
    private EditBox search;
    private String query="";
    private int scroll=0,x,y,end,bottom,leftEnd,right,treeTop,treeBottom,previewBottom;
    private Button apply;
    private record Entry(String key,String label,int depth,ResourceLocation id,boolean folder) {}
    private static final class Folder {
        final TreeMap<String,Folder> folders=new TreeMap<>();
        final TreeMap<String,ResourceLocation> files=new TreeMap<>();
    }

    DisplaySettings(DisplayEntity d) {
        super(Component.translatable("slint_display.settings"));
        pos=d.getBlockPos();panelWidth=d.width();panelHeight=d.height();selected=d.texture();
    }
    private static Component tr(String key,Object... args){return Component.translatable("slint_display.ui."+key,args);}
    private static boolean live(ResourceLocation id){return DisplayTextures.live(id);}
    private static String path(ResourceLocation id){
        String p=id.getPath();
        if(live(id))return p.substring("textures/displays/generated/".length(),p.length()-4)+".slint";
        return p.startsWith("textures/displays/")?p.substring("textures/displays/".length()):p.substring(p.lastIndexOf('/')+1);
    }
    private void refresh(){
        knownLive=DisplayTextures.names();
        selected=DisplayTextures.preferred(selected);
        assets.clear();assets.addAll(knownLive);
        var resources=Minecraft.getInstance().getResourceManager();
        if(resources.getResource(DisplayEntity.DEFAULT).isPresent())assets.add(DisplayEntity.DEFAULT);
        resources.listResources("textures/displays",DisplayEntity::allowed).keySet().stream()
            .filter(id->!live(id)&&DisplayTextures.preferred(id).equals(id)).filter(id->!assets.contains(id)).forEach(assets::add);
        if(!assets.contains(selected))assets.add(selected);
        rebuild();
    }
    private void rebuild(){
        Folder slint=new Folder(),png=new Folder();
        for(ResourceLocation id:assets){
            String name=path(id);
            if(!name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;
            Folder f=live(id)?slint:png;
            String[] parts=name.split("/");
            for(int i=0;i<parts.length-1;i++)f=f.folders.computeIfAbsent(parts[i],k->new Folder());
            f.files.put(parts[parts.length-1],id);
        }
        List<Entry> list=new ArrayList<>();
        append(list,"live","Slint",slint,0);
        append(list,"png","PNG",png,0);
        rows=list;scroll=Math.clamp(scroll,0,maxScroll());
    }
    private void append(List<Entry> out,String key,String label,Folder folder,int depth){
        out.add(new Entry(key,label,depth,null,true));
        if(query.isEmpty()&&collapsed.contains(key))return;
        folder.folders.forEach((name,child)->append(out,key+"/"+name,name,child,depth+1));
        folder.files.forEach((name,id)->out.add(new Entry(key+"/"+name,name,depth+1,id,false)));
    }
    private int visibleRows(){return Math.max(1,(treeBottom-treeTop)/ROW);}
    private int maxScroll(){return Math.max(0,rows.size()-visibleRows());}
    @Override protected void init(){
        int total=Math.min(620,width-16);
        x=(width-total)/2;end=x+total;
        y=Math.max(5,(height-Math.min(350,height-10))/2);
        bottom=height-y;
        leftEnd=x+Math.max(92,total*40/100);
        right=leftEnd+8;
        treeTop=y+65;treeBottom=bottom-36;
        previewBottom=Math.max(y+55,bottom-104);
        search=new EditBox(font,x+10,y+38,leftEnd-x-20,18,tr("search"));
        search.setMaxLength(140);search.setBordered(false);search.setHint(tr("search"));search.setValue(query);
        search.setResponder(s->{query=s;scroll=0;rebuild();});
        addRenderableWidget(search);
        int rx=right+8,rw=end-rx-8,mid=rx+rw/2;
        int controls=bottom-91;
        button(rx,controls+12,18,18,Component.literal("-"),false,()->panelWidth=Math.max(1,panelWidth-1));
        button(mid-22,controls+12,18,18,Component.literal("+"),false,()->panelWidth=Math.min(16,panelWidth+1));
        button(mid+4,controls+12,18,18,Component.literal("-"),false,()->panelHeight=Math.max(1,panelHeight-1));
        button(rx+rw-18,controls+12,18,18,Component.literal("+"),false,()->panelHeight=Math.min(16,panelHeight+1));
        int[][] presets={{1,1},{2,1},{3,1},{3,2},{3,3},{4,2},{4,4}};
        int n=rw>=210?7:4;
        for(int i=0;i<n;i++){
            int a=presets[i][0],b=presets[i][1],bx=rx+i*rw/n,bw=(i+1)*rw/n-i*rw/n-2;
            button(bx,bottom-44,bw,18,Component.literal(a+"\u00d7"+b),false,()->{panelWidth=a;panelHeight=b;});
        }
        int half=(rw-4)/2;
        apply=button(rx,bottom-23,half,18,tr("apply"),true,()->{
            PacketDistributor.sendToServer(new DisplayNetwork.Configure(pos,selected,panelWidth,panelHeight));onClose();
        });
        button(rx+half+4,bottom-23,rw-half-4,18,Component.translatable("gui.cancel"),false,this::onClose);
        int lw=leftEnd-x-20;
        if(minecraft!=null&&minecraft.hasSingleplayerServer()){
            int a=lw/2-2;
            button(x+10,bottom-23,a,18,tr("refresh"),false,this::requestRefresh);
            button(x+10+a+4,bottom-23,lw-a-4,18,tr("folder"),false,this::openFolder);
        }else button(x+10,bottom-23,lw,18,tr("refresh"),false,this::requestRefresh);
        refresh();
    }
    private void requestRefresh(){
        DisplayTextures.refreshResources();
        refresh();
        PacketDistributor.sendToServer(new DisplayNetwork.Refresh());
    }
    private void openFolder(){
        try{
            Path dir=minecraft.gameDirectory.toPath().resolve("slint-displays/source");
            Files.createDirectories(dir);Util.getPlatform().openFile(dir.toFile());
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("SlintDisplay").warn("Cannot open source directory",e);}
    }
    private Button button(int x,int y,int w,int h,Component text,boolean primary,Runnable action){
        return addRenderableWidget(new FlatButton(x,y,w,h,text,primary,action));
    }
    private static final class FlatButton extends Button {
        private final boolean primary;
        FlatButton(int x,int y,int w,int h,Component text,boolean primary,Runnable action){
            super(x,y,w,h,text,b->action.run(),DEFAULT_NARRATION);this.primary=primary;
        }
        @Override public void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int color=!active?0xff263141:primary?(isHoveredOrFocused()?0xff438ee1:0xff2869b7):(isHoveredOrFocused()?0xff34465d:0xff222e40);
            g.fill(getX(),getY(),getX()+getWidth(),getY()+getHeight(),color);
            g.fill(getX(),getY(),getX()+getWidth(),getY()+1,isHoveredOrFocused()?ACCENT:LINE);
            var f=Minecraft.getInstance().font;
            String s=f.plainSubstrByWidth(getMessage().getString(),Math.max(1,getWidth()-4));
            g.drawString(f,s,getX()+(getWidth()-f.width(s))/2,getY()+(getHeight()-8)/2,active?FG:MUTED,false);
        }
    }
    @Override public void tick(){
        if(!knownLive.equals(DisplayTextures.names()))refresh();
        apply.active=DisplayTextures.ready(selected)||knownLive.contains(selected);
    }
    private void label(GuiGraphics g,String text,int px,int py,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(text,Math.max(0,max)),px,py,color,false);
    }
    // Screen.render calls renderBackground before drawing its widgets.
    // We render the vanilla background explicitly, BEFORE our custom UI.
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta) {
        // Intentionally empty: prevent a second blur over the drawn interface.
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);
        g.fill(0,0,width,height,0x80060b12);
        g.fill(x,y,end,bottom,BG);
        g.fill(x,y,end,y+30,PANEL);
        g.fill(x,y+29,end,y+30,LINE);
        label(g,"SLINT DISPLAY",x+10,y+7,leftEnd-x-16,FG);
        label(g,tr("subtitle").getString(),x+10,y+18,end-x-20,MUTED);
        g.fill(x+5,y+33,leftEnd,treeBottom+3,PANEL);
        g.fill(x+8,y+35,leftEnd-8,y+58,BG);
        g.fill(x+8,y+57,leftEnd-8,y+58,LINE);
        for(int i=0;i<visibleRows()&&i+scroll<rows.size();i++){
            Entry e=rows.get(i+scroll);int yy=treeTop+i*ROW;
            boolean hover=mx>=x+6&&mx<leftEnd-7&&my>=yy&&my<yy+ROW;
            boolean sel=!e.folder&&e.id.equals(selected);
            if(sel||hover)g.fill(x+7,yy,leftEnd-7,yy+ROW-1,sel?0xff243f5b:0xff213044);
            if(sel)g.fill(x+7,yy,x+9,yy+ROW-1,ACCENT);
            int px=x+12+Math.min(e.depth*9,Math.max(0,leftEnd-x-55));
            if(e.folder){
                label(g,collapsed.contains(e.key)&&query.isEmpty()?"+":"-",px,yy+5,9,ACCENT);
                label(g,e.label,px+12,yy+5,leftEnd-px-20,FG);
            }else{
                g.fill(px+1,yy+6,px+6,yy+12,live(e.id)?0xff61d5a5:0xff9aaec5);
                label(g,e.label,px+11,yy+5,leftEnd-px-19,sel?FG:MUTED);
            }
        }
        if(maxScroll()>0){
            int span=visibleRows()*ROW,thumb=Math.max(8,span*visibleRows()/rows.size());
            int top=treeTop+(span-thumb)*scroll/maxScroll();
            g.fill(leftEnd-5,treeTop,leftEnd-3,treeTop+span,LINE);
            g.fill(leftEnd-5,top,leftEnd-3,top+thumb,ACCENT);
        }
        g.fill(right,y+33,end-5,bottom-49,PANEL);
        int rx=right+8,rw=end-rx-8;
        label(g,path(selected),rx,y+39,rw,FG);
        DisplayTextures.Size size=DisplayTextures.size(selected);
        String kind=live(selected)?"SLINT / "+(DisplayTextures.current(selected)?"LIVE":DisplayTextures.ready(selected)?tr("cached").getString():tr("loading").getString()):"PNG";
        label(g,kind+(size==null?"":"  \u00b7  "+size.width()+"\u00d7"+size.height()),rx,y+50,rw,live(selected)?0xff61d5a5:MUTED);
        int top=y+63,ph=previewBottom-top;
        if(ph>4){
            g.fill(rx,top,rx+rw,previewBottom,0xff080d15);
            ResourceLocation actual=DisplayTextures.resolve(selected);
            size=DisplayTextures.size(selected);
            if(DisplayTextures.ready(selected)&&actual.equals(selected)&&size!=null){
                float scale=Math.min((float)(rw-4)/size.width(),(float)(ph-4)/size.height());
                int pw=Math.max(1,Math.round(size.width()*scale)),hh=Math.max(1,Math.round(size.height()*scale));
                g.blit(actual,rx+(rw-pw)/2,top+(ph-hh)/2,pw,hh,0f,0f,size.width(),size.height(),size.width(),size.height());
            }else g.drawCenteredString(font,tr("loading"),rx+rw/2,top+(ph-8)/2,MUTED);
        }else if(live(selected))DisplayTextures.resolve(selected);
        int controls=bottom-91,mid=rx+rw/2;
        label(g,tr("width").getString(),rx,controls,rw/2-3,MUTED);
        label(g,tr("height").getString(),mid+4,controls,rw/2-4,MUTED);
        g.drawCenteredString(font,Integer.toString(panelWidth),(rx+18+mid-22)/2,controls+17,FG);
        g.drawCenteredString(font,Integer.toString(panelHeight),(mid+22+rx+rw-18)/2,controls+17,FG);
        label(g,tr("presets").getString(),rx,bottom-55,rw,MUTED);
        super.render(g,mx,my,delta);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0&&mx>=x+5&&mx<leftEnd&&my>=treeTop&&my<treeTop+visibleRows()*ROW){
            int index=scroll+(int)(my-treeTop)/ROW;
            if(index<rows.size()){
                Entry e=rows.get(index);
                if(e.folder){if(!collapsed.add(e.key))collapsed.remove(e.key);rebuild();}
                else selected=e.id;
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(mx>=x&&mx<leftEnd&&my>=treeTop&&my<treeBottom){
            scroll=Math.clamp(scroll+(vertical<0?1:vertical>0?-1:0),0,maxScroll());return true;
        }
        return super.mouseScrolled(mx,my,horizontal,vertical);
    }
    @Override public boolean isPauseScreen(){return false;}
}
