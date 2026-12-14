package com.example.guideskint;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(GuideSkintMod.MODID)
public class GuideSkintMod {
    public static final String MODID = "guideskint";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final RegistryObject<EntityType<SeatEntity>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).noSave().noSummon().fireImmune()
                    .clientTrackingRange(10).updateInterval(20).build("seat"));

    public static final RegistryObject<Block> GUIDE_SKINT =BLOCKS.register("guide_skint", GuideSkintBlock::new);

    public static final RegistryObject<Item> GUIDE_SKINT_ITEM = ITEMS.register("guide_skint",
            () -> new GuideSkintItem(GUIDE_SKINT.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<GuideSkintBlockEntity>> GUIDE_SKINT_BE =
            BLOCK_ENTITIES.register("guide_skint",
                    () -> BlockEntityType.Builder.of(GuideSkintBlockEntity::new, GUIDE_SKINT.get()).build(null));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.guideskint"))
                    .icon(() -> new ItemStack(GUIDE_SKINT_ITEM.get()))
                    .displayItems((params, output) -> output.accept(GUIDE_SKINT_ITEM.get()))
                    .build());

    public GuideSkintMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(NetworkHandler::register);
    }
}
