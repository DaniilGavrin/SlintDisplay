package ru.bytewizard;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;

@Mod(slintdisplay.MODID)
public class slintdisplay {
    public static final String MODID = "slint_display";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredBlock<DisplayBlock> DISPLAY = BLOCKS.register("display",
        () -> new DisplayBlock(BlockBehaviour.Properties.of().strength(2).noOcclusion()));
    public static final DeferredItem<BlockItem> DISPLAY_ITEM = ITEMS.registerSimpleBlockItem("display", DISPLAY);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisplayEntity>> DISPLAY_ENTITY = ENTITIES.register("display",
        () -> BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("displays",
        () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.slint_display"))
            .icon(() -> DISPLAY_ITEM.get().getDefaultInstance())
            .displayItems((p, out) -> out.accept(DISPLAY_ITEM.get())).build());

    public slintdisplay(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener(DisplayNetwork::register);
    }
}
