package ru.bytewizard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

final class DisplayGroups {
    private DisplayGroups() {}
    static BlockPos tile(BlockPos origin, Direction facing, int x, int y) {
        return origin.relative(facing.getCounterClockWise(), x).below(y);
    }
    static void clear(Level level, DisplayEntity source) {
        BlockPos origin = source.origin();
        Direction facing = source.getBlockState().getValue(DisplayBlock.FACING);
        int w = source.width(), h = source.height();
        for (int y=0;y<h;y++) for (int x=0;x<w;x++) {
            BlockPos pos = tile(origin, facing, x, y);
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof DisplayEntity cell
                && cell.getBlockState().getValue(DisplayBlock.FACING)==facing
                && cell.origin().equals(origin) && cell.width()==w && cell.height()==h) {
                cell.configure(cell.texture(), 1, 1, 0, 0);
            }
        }
    }
    static void apply(ServerPlayer player, DisplayNetwork.Configure packet) {
        Level level = player.level();
        BlockPos clicked = packet.pos();
        if (!player.mayBuild() || player.isSpectator() || !level.hasChunkAt(clicked)
            || player.distanceToSqr(Vec3.atCenterOf(clicked)) > 64
            || !(level.getBlockEntity(clicked) instanceof DisplayEntity source)) return;
        int w=packet.width(), h=packet.height();
        if (w<1 || h<1 || w>DisplayEntity.MAX_SIDE || h>DisplayEntity.MAX_SIDE || !DisplayEntity.allowed(packet.texture())) return;
        BlockPos origin = source.origin();
        Direction facing = source.getBlockState().getValue(DisplayBlock.FACING);
        // Existing groups are edited at their original top-left corner.
        List<DisplayEntity> cells = new ArrayList<>();
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            BlockPos p=tile(origin,facing,x,y);
            if (!level.hasChunkAt(p) || !level.mayInteract(player,p)
                || !(level.getBlockEntity(p) instanceof DisplayEntity cell)
                || cell.getBlockState().getValue(DisplayBlock.FACING)!=facing
                || ((cell.width()>1 || cell.height()>1) && !cell.origin().equals(origin))) {
                player.sendSystemMessage(Component.translatable("slint_display.group.invalid"));
                return;
            }
            cells.add(cell);
        }
        // Validate the old group too before clearing it; do not modify unloaded or protected cells.
        for(int y=0;y<source.height();y++) for(int x=0;x<source.width();x++) {
            BlockPos p=tile(origin,facing,x,y);
            if (!level.hasChunkAt(p) || !level.mayInteract(player,p)) {
                player.sendSystemMessage(Component.translatable("slint_display.group.invalid"));
                return;
            }
        }
        clear(level, source);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) cells.get(y*w+x).configure(packet.texture(),w,h,x,y);
        player.sendSystemMessage(Component.translatable("slint_display.group.saved",w,h));
    }
}
