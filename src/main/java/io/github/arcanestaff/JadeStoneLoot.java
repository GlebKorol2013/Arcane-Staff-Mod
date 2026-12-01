package io.github.arcanestaff;

import java.util.Map;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;

final class JadeStoneLoot {
    private static final Map<ResourceKey<LootTable>, Float> CHEST_CHANCES = Map.of(
            BuiltInLootTables.WOODLAND_MANSION, 0.32F,
            BuiltInLootTables.DESERT_PYRAMID, 0.18F,
            BuiltInLootTables.PILLAGER_OUTPOST, 0.25F,
            BuiltInLootTables.JUNGLE_TEMPLE, 0.22F,
            BuiltInLootTables.ANCIENT_CITY, 0.14F);

    private JadeStoneLoot() {}

    static void register() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            Float chance = CHEST_CHANCES.get(key);
            if (chance == null) return;
            // Match the structure table by ID, even when a built-in or custom data pack supplies it.
            // Add one independent roll; leave all other loot pools intact.
            table.withPool(LootPool.lootPool()
                    .setRolls(Holder.direct(new ConstantValue(1)))
                    .when(Holder.direct(LootItemRandomChanceCondition.randomChance(chance).build()))
                    .add(LootItem.lootTableItem(ArcaneStaff.JADE_STONE)));
        });
    }
}
