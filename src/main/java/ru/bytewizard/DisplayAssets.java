package ru.bytewizard;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.MessageDigest;
import java.io.*;
import javax.imageio.ImageIO;

public final class DisplayAssets {
    public static final int LIMIT=900_000;
    private static final Path ROOT=FMLPaths.GAMEDIR.get().resolve("slint-displays");
    private static final ScheduledExecutorService WORK=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"slint-export");t.setDaemon(true);return t;});
    private static volatile Map<String,Asset> assets=Map.of();
    private static final Map<UUID,Long> requests=new HashMap<>();
    private static volatile MinecraftServer active;
    private static ScheduledFuture<?> periodic;
    private static final java.util.concurrent.atomic.AtomicBoolean queued=new java.util.concurrent.atomic.AtomicBoolean();
    private static long lastManual;
    private static String lastDiscovery="";
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("SlintDisplay");
    private record Asset(String fingerprint, byte[] png, String hash) {}
    private DisplayAssets() {}
    public static ResourceLocation id(String name) {return ResourceLocation.fromNamespaceAndPath(slintdisplay.MODID,"textures/displays/generated/"+name+".png");}
    public static String hash(byte[] bytes) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    public static boolean valid(byte[] png) {
        if(png.length<33 || png.length>LIMIT) return false;
        java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(png);
        if(b.getLong()!=0x89504e470d0a1a0aL || b.getInt()!=13 || b.getInt()!=0x49484452) return false;
        int w=b.getInt(),h=b.getInt();
        return w>0 && h>0 && w<=2048 && h<=2048 && (long)w*h<=4_194_304;
    }
    private static String relativeName(Path root, Path file) {
        return root.relativize(file).toString().replace('\\','/').replaceFirst("\\.slint$","");
    }
    public static synchronized void start(MinecraftServer server) {
        if(periodic!=null)periodic.cancel(false);
        active=server;assets=Map.of();requests.clear();lastManual=0;lastDiscovery="";
        LOG.info("Watching Slint sources in {}",ROOT.resolve("source").toAbsolutePath());
        periodic=WORK.scheduleWithFixedDelay(()->scan(server),0,2,TimeUnit.SECONDS);
    }
    public static synchronized void stop(MinecraftServer server) {
        if(active!=server)return;
        active=null;
        if(periodic!=null)periodic.cancel(false);
        periodic=null;assets=Map.of();requests.clear();
    }
    public static void refresh(ServerPlayer player) {
        MinecraftServer server=player.getServer();
        if(server==null||active!=server)return;
        catalog(player);
        long now=System.nanoTime();
        if(now-lastManual<2_000_000_000L||!queued.compareAndSet(false,true))return;
        lastManual=now;
        WORK.execute(()->{try{scan(server);}finally{queued.set(false);}});
    }
    private static void scan(MinecraftServer server) {
        if(active!=server)return;
        Map<String,Asset> previous=assets;
            try {
                Path src=ROOT.resolve("source"), cache=ROOT.resolve("cache");
                Files.createDirectories(src);Files.createDirectories(cache);
                List<Path> sources=new ArrayList<>();
                List<String> rejected=new ArrayList<>();
                try(var stream=Files.walk(src)){
                    for(Path p:stream.filter(f->Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)).sorted().toList()){
                        String file=p.getFileName().toString();
                        if(!file.toLowerCase(Locale.ROOT).endsWith(".slint")){
                            if(file.toLowerCase(Locale.ROOT).endsWith(".slint.txt"))rejected.add(src.relativize(p)+" (remove .txt extension)");
                            continue;
                        }
                        String name=relativeName(src,p);
                        if(!file.endsWith(".slint")||!DisplayEntity.validAssetName(name)){rejected.add(src.relativize(p)+" (use lowercase ASCII letters, digits, _ or -)");continue;}
                        if(sources.size()>=64){rejected.add(src.relativize(p)+" (64-source limit)");continue;}
                        sources.add(p);
                    }
                }
                String discovery=sources.stream().map(p->relativeName(src,p)).toList()+" / "+rejected;
                if(!discovery.equals(lastDiscovery)){
                    lastDiscovery=discovery;
                    LOG.info("Discovered Slint sources: {}",sources.stream().map(p->relativeName(src,p)).toList());
                    if(!rejected.isEmpty())LOG.warn("Skipped Slint files: {}",rejected);
                }
                // Hash all local dependencies, not only the top-level source.
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(var stream=Files.walk(src)){
                    long total=0;
                    for(Path p:stream.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).sorted().toList()){
                        total+=Files.size(p);if(total>32L*1024*1024)throw new IOException("Source tree exceeds 32 MiB");
                        digest.update(src.relativize(p).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        digest.update(Files.readAllBytes(p));
                    }
                }
                String fingerprint=HexFormat.of().formatHex(digest.digest());
                Map<String,Asset> next=new TreeMap<>();
                for(Path source:sources){
                    String name=relativeName(src,source);
                    Asset old=previous.get(name);
                    if(old!=null && old.fingerprint.equals(fingerprint)){next.put(name,old);continue;}
                    Path png=cache.resolve(name+".png"), stamp=cache.resolve(name+".sha256");
                    try {
                        Files.createDirectories(png.getParent());
                        byte[] bytes=null;
                        if(Files.isRegularFile(png) && Files.isRegularFile(stamp) && Files.size(png)<=LIMIT && Files.readString(stamp).equals(fingerprint))bytes=Files.readAllBytes(png);
                        if(bytes==null || !valid(bytes)){
                            Path temp=Files.createTempFile(png.getParent(),"slint-",".png");
                            try {
                                String viewer=System.getProperty("slint.display.viewer","slint-viewer");
                                Process proc=new ProcessBuilder(viewer,"--screenshot",temp.toAbsolutePath().toString(),source.toAbsolutePath().toString())
                                    .directory(source.getParent().toFile()).redirectErrorStream(true).redirectOutput(cache.resolve(name+".log").toFile()).start();
                                if(!proc.waitFor(30,TimeUnit.SECONDS)){proc.destroyForcibly();throw new IOException("Slint timeout");}
                                if(proc.exitValue()!=0 || Files.size(temp)>LIMIT)throw new IOException("Slint export failed or PNG exceeds limit");
                                bytes=Files.readAllBytes(temp);
                                if(!valid(bytes) || ImageIO.read(new ByteArrayInputStream(bytes))==null)throw new IOException("Invalid PNG");
                                Files.move(temp,png,StandardCopyOption.REPLACE_EXISTING);Files.writeString(stamp,fingerprint);
                                org.slf4j.LoggerFactory.getLogger("SlintDisplay").info("Exported {} -> {} SHA-256 {}",source,png,hash(bytes));
                            } finally {Files.deleteIfExists(temp);}
                        }
                        next.put(name,new Asset(fingerprint,bytes,hash(bytes)));
                    } catch(Exception e) {
                        if(old!=null)next.put(name,old);
                        else if(Files.isRegularFile(png) && Files.size(png)<=LIMIT){
                            byte[] previous=Files.readAllBytes(png);if(valid(previous))next.put(name,new Asset("",previous,hash(previous)));
                        }
                        org.slf4j.LoggerFactory.getLogger("SlintDisplay").warn("Cannot export {}",name,e);
                    }
                }
                synchronized(DisplayAssets.class){
                    if(active!=server)return;
                    boolean changed=!previous.keySet().equals(next.keySet()) || next.entrySet().stream().anyMatch(e->!Objects.equals(e.getValue().hash,Optional.ofNullable(previous.get(e.getKey())).map(Asset::hash).orElse("")));
                    assets=Map.copyOf(next);
                    if(changed)server.execute(()->{
                        if(active!=server)return;
                        LOG.info("Publishing display catalog: {}",assets.keySet());
                        for(ServerPlayer p:server.getPlayerList().getPlayers())catalog(p);
                    });
                }
            } catch(Exception e){LOG.warn("Display scan failed",e);}
    }
    public static void catalog(ServerPlayer p) {
        Map<ResourceLocation,String> entries=new TreeMap<>();
        assets.forEach((name,asset)->entries.put(id(name),asset.hash));
        PacketDistributor.sendToPlayer(p,new DisplayNetwork.Catalog(entries));
    }
    public static void request(ServerPlayer p,ResourceLocation id,String hash) {
        if(!DisplayEntity.allowed(id) || !id.getPath().startsWith("textures/displays/generated/"))return;
        long now=System.nanoTime();Long last=requests.get(p.getUUID());if(last!=null && now-last<100_000_000L)return;
        requests.put(p.getUUID(),now);
        String name=id.getPath().substring("textures/displays/generated/".length(),id.getPath().length()-4);
        if(!DisplayEntity.validAssetName(name))return;
        Asset asset=assets.get(name);
        if(asset!=null && asset.hash.equals(hash)){
            PacketDistributor.sendToPlayer(p,new DisplayNetwork.Image(id,hash,asset.png));
            org.slf4j.LoggerFactory.getLogger("SlintDisplay").info("Sent texture {} SHA-256 {} to {}",id,hash,p.getGameProfile().getName());
        }
    }
}
