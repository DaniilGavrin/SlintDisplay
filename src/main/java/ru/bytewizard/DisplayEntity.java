package ru.bytewizard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class DisplayEntity extends BlockEntity {
    public static final int MAX_SIDE = 16;
    public static final ResourceLocation DEFAULT = ResourceLocation.fromNamespaceAndPath(slintdisplay.MODID, "textures/block/test_screen.png");
    private ResourceLocation texture = DEFAULT;
    private int width = 1, height = 1, column = 0, row = 0;
    public DisplayEntity(BlockPos pos, BlockState state) {
        super(slintdisplay.DISPLAY_ENTITY.get(), pos, state);
    }
    public ResourceLocation texture() { return texture; }
    public int width() { return width; }
    public int height() { return height; }
    public int column() { return column; }
    public int row() { return row; }
    public BlockPos origin() {
        return getBlockPos().relative(getBlockState().getValue(DisplayBlock.FACING).getCounterClockWise(), -column).above(row);
    }
    public static boolean validAssetName(String name) {
        return name != null && name.length() <= 140 && name.matches("(?:[a-z0-9_-]{1,64}/)*[a-z0-9_-]{1,64}");
    }
    public static boolean allowed(ResourceLocation id) {
        return id != null && id.getNamespace().equals(slintdisplay.MODID)
            && (id.equals(DEFAULT) || (id.getPath().startsWith("textures/displays/")
            && id.getPath().endsWith(".png") && !id.getPath().contains("..") && id.getPath().length() <= 180));
    }
    void configure(ResourceLocation image, int w, int h, int x, int y) {
        texture = image; width = w; height = h; column = x; row = y;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Texture", texture.toString());
        tag.putInt("Width", width); tag.putInt("Height", height);
        tag.putInt("Column", column); tag.putInt("Row", row);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Texture"));
        texture = allowed(id) ? id : DEFAULT;
        width = Math.clamp(tag.getInt("Width"), 1, MAX_SIDE);
        height = Math.clamp(tag.getInt("Height"), 1, MAX_SIDE);
        column = Math.clamp(tag.getInt("Column"), 0, width - 1);
        row = Math.clamp(tag.getInt("Row"), 0, height - 1);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
