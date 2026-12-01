package io.github.arcanestaff;

import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

public final class ArcaneStaff implements ModInitializer {
    public static final String ID = "arcane_staff";
    public static final DataComponentType<SpellMode> MODE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("mode"), DataComponentType.<SpellMode>builder()
                    .persistent(SpellMode.CODEC).networkSynchronized(SpellMode.STREAM_CODEC).build());
    public static final ResourceKey<Item> STAFF_KEY = ResourceKey.create(Registries.ITEM, id("staff"));
    public static final Item STAFF = Registry.register(BuiltInRegistries.ITEM, STAFF_KEY,
            new StaffItem(new Item.Properties().setId(STAFF_KEY).stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final ResourceKey<Item> JADE_STONE_KEY = ResourceKey.create(Registries.ITEM, id("magical_jade_stone"));
    public static final Item JADE_STONE = Registry.register(BuiltInRegistries.ITEM, JADE_STONE_KEY,
            new Item(new Item.Properties().setId(JADE_STONE_KEY).rarity(Rarity.RARE)
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("tooltip.arcane_staff.jade_stone").withStyle(ChatFormatting.GRAY))))));
    private static final ResourceKey<CreativeModeTab> INGREDIENTS = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("ingredients"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        Clones.register();
        JadeStoneLoot.register();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(entries -> entries.accept(STAFF));
        CreativeModeTabEvents.modifyOutputEvent(INGREDIENTS).register(entries -> entries.accept(JADE_STONE));
        PayloadTypeRegistry.serverboundPlay().register(SpellPackets.Select.TYPE, SpellPackets.Select.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SpellPackets.Cast.TYPE, SpellPackets.Cast.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SpellPackets.Select.TYPE,
                (payload, context) -> Spellcasting.select(context.player(), payload.mode()));
        ServerPlayNetworking.registerGlobalReceiver(SpellPackets.Cast.TYPE,
                (payload, context) -> Spellcasting.cast(context.player(), payload.summon()));
    }
}
