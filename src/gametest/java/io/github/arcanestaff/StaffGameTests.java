package io.github.arcanestaff;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class StaffGameTests {
    @GameTest
    public void recipeAndModePersistence(GameTestHelper test) {
        var grid = CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(ArcaneStaff.JADE_STONE), ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT), ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY));
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, ArcaneStaff.id("staff"));
        var match = test.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, test.getLevel());
        test.assertTrue(match.isPresent() && match.get().id().equals(key), "Staff recipe did not match the specified pattern");
        var recipe = match.orElseThrow().value();
        test.assertFalse(recipe.matches(CraftingInput.of(1, 3, List.of(new ItemStack(Items.STICK),
                new ItemStack(Items.GOLD_INGOT), new ItemStack(ArcaneStaff.JADE_STONE))), test.getLevel()),
                "The reversed column should not craft the staff");
        test.assertFalse(recipe.matches(CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.AMETHYST_SHARD),
                ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.REDSTONE),
                new ItemStack(Items.BLAZE_ROD), ItemStack.EMPTY, ItemStack.EMPTY)), test.getLevel()),
                "The original recipe should no longer craft the staff");
        ItemStack crafted = recipe.assemble(grid);
        test.assertTrue(crafted.is(ArcaneStaff.STAFF) && crafted.getCount() == 1 && crafted.get(ArcaneStaff.MODE) == null,
                "The recipe must craft a single unbound staff");
        var ops = RegistryOps.create(NbtOps.INSTANCE, test.getLevel().registryAccess());
        for (SpellMode mode : SpellMode.values()) {
            crafted.set(ArcaneStaff.MODE, mode);
            var tag = ItemStack.CODEC.encodeStart(ops, crafted).getOrThrow();
            ItemStack restored = ItemStack.CODEC.parse(ops, tag).getOrThrow();
            test.assertTrue(restored.is(ArcaneStaff.STAFF) && restored.get(ArcaneStaff.MODE) == mode,
                    "Item mode not preserved by the world/inventory codec: " + mode);
        }
        test.succeed();
    }

    @GameTest
    public void jadeLootAddsOneRareDropToEachStructure(GameTestHelper test) {
        var expected = Map.of(BuiltInLootTables.WOODLAND_MANSION, 0.32, BuiltInLootTables.DESERT_PYRAMID, 0.18,
                BuiltInLootTables.PILLAGER_OUTPOST, 0.25, BuiltInLootTables.JUNGLE_TEMPLE, 0.22, BuiltInLootTables.ANCIENT_CITY, 0.14);
        var registries = test.getLevel().getServer().reloadableRegistries();
        LootParams params = chestLootParams(test, Vec3.ZERO);
        int trials = 512;
        for (var entry : expected.entrySet()) {
            LootTable table = registries.getLootTable(entry.getKey());
            RandomSource seeds = RandomSource.create(263110);
            int hits = 0;
            int vanillaItems = 0;
            for (int i = 0; i < trials; i++) {
                var drops = table.getRandomItems(params, seeds.nextLong());
                int count = jadeCount(drops);
                test.assertTrue(count <= 1, "More than one jade in one roll: " + entry.getKey());
                if (count > 0) hits++;
                if (drops.stream().anyMatch(stack -> !stack.is(ArcaneStaff.JADE_STONE))) vanillaItems++;
            }
            double actual = (double) hits / trials;
            test.assertTrue(hits > 0 && Math.abs(actual - entry.getValue()) < 0.07,
                    "Unexpected jade distribution in " + entry.getKey() + ": " + actual);
            test.assertTrue(vanillaItems > trials * 0.9, "Original loot seems missing from " + entry.getKey());
        }
        LootTable unrelated = registries.getLootTable(BuiltInLootTables.IGLOO_CHEST);
        for (long seed = 1; seed <= 64; seed++) {
            test.assertTrue(jadeCount(unrelated.getRandomItems(params, seed)) == 0, "Jade was added to an unrelated chest");
        }
        test.succeed();
    }

    @GameTest(maxTicks = 40)
    public void lootingJadeUnlocksTheStaffRecipeInSurvival(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 3.5);
        BlockPos pos = new BlockPos(4, 2, 3);
        test.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = test.getBlockEntity(pos, ChestBlockEntity.class);
        var key = BuiltInLootTables.PILLAGER_OUTPOST;
        LootParams params = chestLootParams(test, Vec3.atCenterOf(test.absolutePos(pos)));
        LootTable table = test.getLevel().getServer().reloadableRegistries().getLootTable(key);
        long seed = 1;
        while (seed <= 1000 && jadeCount(table.getRandomItems(params, seed)) == 0) seed++;
        test.assertTrue(seed <= 1000, "Could not find an outpost chest seed producing jade");
        chest.setLootTable(key, seed);
        chest.unpackLootTable(player);
        ResourceKey<Recipe<?>> recipe = ResourceKey.create(Registries.RECIPE, ArcaneStaff.id("staff"));
        test.assertFalse(player.getRecipeBook().contains(recipe), "Staff recipe was known before picking up jade");
        ItemStack gem = ItemStack.EMPTY;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(ArcaneStaff.JADE_STONE)) {
                gem = chest.removeItem(slot, 1);
                break;
            }
        }
        test.assertTrue(gem.is(ArcaneStaff.JADE_STONE), "The real outpost chest did not contain the loot table's stone");
        test.assertTrue(player.getInventory().add(gem), "Could not transfer jade to the survival player's inventory");
        test.succeedWhen(() -> {
            test.assertTrue(player.getRecipeBook().contains(recipe), "Picking up jade did not unlock the staff recipe");
            remove(player);
        });
    }

    private static LootParams chestLootParams(GameTestHelper test, Vec3 origin) {
        return new LootParams.Builder(test.getLevel()).withParameter(LootContextParams.ORIGIN, origin)
                .create(LootContextParamSets.CHEST);
    }

    private static int jadeCount(List<ItemStack> drops) {
        return drops.stream().filter(stack -> stack.is(ArcaneStaff.JADE_STONE)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest
    public void rejectsWrongHandAndTriggerAndSharesCooldown(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 2.5);
        ItemStack staff = new ItemStack(ArcaneStaff.STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, staff);
        test.assertFalse(Spellcasting.select(player, SpellMode.FIRE), "Off-hand staff was accepted");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        test.assertFalse(Spellcasting.cast(player, false), "An unbound staff cast a spell");
        test.assertTrue(Spellcasting.select(player, SpellMode.FIRE), "Could not select fire mode");
        test.assertFalse(Spellcasting.cast(player, true), "Summon trigger cast a fireball");
        test.assertTrue(Spellcasting.cast(player, false), "Correct fire input did not cast");
        test.assertTrue(player.getCooldowns().isOnCooldown(staff), "A cast failed to start the cooldown");
        ItemStack replacement = new ItemStack(ArcaneStaff.STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, replacement);
        test.assertTrue(Spellcasting.select(player, SpellMode.CLONES), "Cooling down must not lock the menu");
        test.assertTrue(staff.get(ArcaneStaff.MODE) == SpellMode.FIRE, "Mode changed on the other staff");
        test.assertFalse(Spellcasting.cast(player, true), "Switching staff or mode bypassed cooldown");
        player.getCooldowns().removeCooldown(ArcaneStaff.id("staff"));
        test.assertFalse(Spellcasting.cast(player, false), "Attack input cast a summon");
        test.assertTrue(Spellcasting.cast(player, true) && Clones.activeCount(player) == 1,
                "Summon input did not create a random clone");
        finish(test, player);
    }

    @GameTest(maxTicks = 30)
    public void lightningHitsAimedMob(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 1.5);
        Mob target = test.spawnWithNoFreeWill(EntityTypes.COW, 3, 2, 6);
        aim(player, target.getBoundingBox().getCenter());
        Spellcasting.select(player, SpellMode.LIGHTNING);
        test.assertTrue(Spellcasting.cast(player, false), "Lightning cast failed");
        LightningBolt bolt = test.findOneEntity(EntityTypes.LIGHTNING_BOLT);
        test.assertTrue(bolt.distanceToSqr(target) < 0.1, "Lightning didn't select the mob under the crosshair");
        test.succeedWhen(() -> {
            test.assertTrue(target.getHealth() < target.getMaxHealth(), "Lightning did not do damage");
            remove(player);
        });
    }

    @GameTest(maxTicks = 30)
    public void lightningStopsAtAWall(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 0.5);
        test.setBlock(3, 2, 3, Blocks.OBSIDIAN);
        test.setBlock(3, 3, 3, Blocks.OBSIDIAN);
        Mob target = test.spawnWithNoFreeWill(EntityTypes.COW, 3, 2, 7);
        aim(player, target.getBoundingBox().getCenter());
        Spellcasting.select(player, SpellMode.LIGHTNING);
        test.assertTrue(Spellcasting.cast(player, false), "Lightning should also hit blocks");
        LightningBolt bolt = test.findOneEntity(EntityTypes.LIGHTNING_BOLT);
        test.assertTrue(Math.abs(bolt.getZ() - test.absoluteVec(new Vec3(3.5, 3, 3)).z()) < 0.05,
                "Lightning skipped the wall before the target");
        test.runAfterDelay(8, () -> {
            test.assertTrue(target.getHealth() == target.getMaxHealth(), "A mob far behind the impact was hit");
            finish(test, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void fireballFliesAndDamages(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 1.5);
        Mob target = test.spawnWithNoFreeWill(EntityTypes.COW, 3, 2, 6);
        aim(player, target.getBoundingBox().getCenter());
        Spellcasting.select(player, SpellMode.FIRE);
        test.assertTrue(Spellcasting.cast(player, false), "Fireball cast failed");
        LargeFireball fireball = test.findOneEntity(EntityTypes.FIREBALL);
        Vec3 start = fireball.position();
        test.assertTrue(fireball.getOwner() == player, "The fireball has no caster attribution");
        test.runAfterDelay(2, () -> test.assertTrue(fireball.position().distanceTo(start) > 0.7, "Fireball didn't travel"));
        test.succeedWhen(() -> {
            test.assertTrue(fireball.isRemoved() && target.getHealth() < target.getMaxHealth(),
                    "Fireball did not collide and damage the target");
            remove(player);
        });
    }

    @GameTest(maxTicks = 110)
    public void chickenAuraIsOwnerOnlyAndExpires(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 2.5);
        ServerPlayer visitor = player(test, 2.5, 2.5);
        Mob chicken = Clones.spawn(player, Clones.Kind.CHICKEN);
        test.assertTrue(chicken instanceof ChickenClone, "Chicken clone did not spawn on open floor");
        test.runAfterDelay(22, () -> {
            test.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "Summoner didn't receive Slow Falling");
            test.assertFalse(visitor.hasEffect(MobEffects.SLOW_FALLING), "Slow Falling was given to a bystander");
            chicken.discard();
        });
        test.runAfterDelay(88, () -> {
            test.assertFalse(player.hasEffect(MobEffects.SLOW_FALLING), "Aura persisted after the clone was gone");
            finish(test, player, visitor);
        });
    }

    @GameTest(maxTicks = 110)
    public void zombieSeeksAndAttacksHostileMob(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 2.5);
        Mob zombie = Clones.spawn(player, Clones.Kind.ZOMBIE);
        test.assertTrue(zombie instanceof ZombieClone, "Zombie clone did not spawn");
        test.assertTrue(zombie.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) < 0.20, "Zombie clone is not slow");
        Mob cow = test.spawnWithNoFreeWill(EntityTypes.COW, 3, 2, 2);
        Mob enemy = test.spawnWithNoFreeWill(EntityTypes.SKELETON, 3, 2, 6);
        test.succeedWhen(() -> {
            test.assertTrue(enemy.getHealth() < enemy.getMaxHealth(), "Zombie did not walk over and attack the skeleton");
            test.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Zombie attacked a passive animal");
            test.assertTrue(player.getHealth() == player.getMaxHealth(), "Zombie attacked its owner");
            zombie.discard();
            remove(player);
        });
    }

    @GameTest(maxTicks = 120)
    public void creeperPursuesNearestThreatAndSparesItsSummoner(GameTestHelper test) {
        floor(test);
        ServerPlayer owner = player(test, 3.5, 2.5);
        Mob creeper = Clones.spawn(owner, Clones.Kind.CREEPER);
        Mob chicken = Clones.spawn(owner, Clones.Kind.CHICKEN);
        test.assertTrue(creeper instanceof CreeperClone && chicken != null, "Creeper or allied chicken did not spawn");
        Mob nearest = test.spawnWithNoFreeWill(EntityTypes.SKELETON, 3, 2, 7);
        test.spawnWithNoFreeWill(EntityTypes.SKELETON, 7, 2, 7);
        Vec3 spawn = creeper.position();
        test.runAfterDelay(14, () -> {
            test.assertTrue(creeper.getTarget() == nearest, "Creeper didn't choose the nearest threat");
            test.assertTrue(creeper.position().distanceTo(spawn) > 0.05, "Creeper didn't walk toward the threat");
        });
        test.succeedWhen(() -> {
            test.assertTrue(creeper.isRemoved() && nearest.getHealth() < nearest.getMaxHealth(),
                    "Creeper didn't detonate near the threat");
            test.assertTrue(owner.getHealth() == owner.getMaxHealth(), "Own clone's blast damaged the summoner");
            test.assertTrue(chicken.getHealth() == chicken.getMaxHealth(), "Own clone's blast damaged an allied clone");
            chicken.discard();
            remove(owner);
        });
    }

    @GameTest(maxTicks = 110)
    public void clonesFollowAndStopExistingWithoutOwner(GameTestHelper test) {
        floor(test);
        ServerPlayer owner = player(test, 2.5, 2.5);
        Mob chicken = Clones.spawn(owner, Clones.Kind.CHICKEN);
        test.assertTrue(chicken != null, "Chicken did not spawn");
        Vec3 away = test.absoluteVec(new Vec3(6.5, 2, 5.5));
        owner.snapTo(away.x(), away.y(), away.z(), 0, 0);
        test.runAfterDelay(55, () -> {
            test.assertTrue(chicken.distanceToSqr(owner) < 7.0, "Chicken didn't follow owner out of combat");
            owner.setGameMode(GameType.SPECTATOR);
        });
        test.runAfterDelay(62, () -> {
            test.assertTrue(chicken.isRemoved() && Clones.activeCount(owner) == 0, "Clone wasn't cleaned up after losing owner");
            finish(test, owner);
        });
    }

    @GameTest
    public void cloneCapAndSafeSpawn(GameTestHelper test) {
        floor(test);
        ServerPlayer player = player(test, 3.5, 3.5);
        Mob first = Clones.spawn(player, Clones.Kind.CHICKEN);
        Mob second = Clones.spawn(player, Clones.Kind.ZOMBIE);
        Mob third = Clones.spawn(player, Clones.Kind.CREEPER);
        test.assertTrue(first != null && second != null && third != null && Clones.activeCount(player) == 3, "Expected three clones");
        test.assertFalse(first.getBoundingBox().intersects(second.getBoundingBox()) || second.getBoundingBox().intersects(third.getBoundingBox())
                || first.getBoundingBox().intersects(third.getBoundingBox()), "Clone spawned on top of another clone");
        test.assertTrue(Clones.spawn(player, Clones.Kind.ZOMBIE) == null, "Clone cap was bypassed");
        first.discard();
        test.assertTrue(Clones.spawn(player, Clones.Kind.ZOMBIE) != null, "Discarded clone still used a slot");
        finish(test, player);
    }

    private static void floor(GameTestHelper test) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.OBSIDIAN);
    }

    private static ServerPlayer player(GameTestHelper test, double x, double z) {
        // The legacy GameTest mock always reports Creative and receives no network-loop ticks.
        // Use a regular survival player with an embedded connection; tick the missing connection path.
        var level = test.getLevel();
        var server = level.getServer();
        var list = server.getPlayerList();
        list.setViewDistance(2);
        list.setSimulationDistance(2);
        UUID uuid = UUID.randomUUID();
        var profile = new GameProfile(uuid, "Tester_" + uuid.toString().substring(0, 8));
        var cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, level, profile, cookie.clientInformation()) {
            @Override public void tick() { super.tick(); doTick(); }
        };
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        list.placeNewPlayer(connection, player, cookie);
        Vec3 p = test.absoluteVec(new Vec3(x, 2, z));
        player.snapTo(p.x(), p.y(), p.z(), 0, 0);
        player.setGameMode(GameType.SURVIVAL);
        test.assertFalse(player.getAbilities().invulnerable, "Test player is not in survival");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ArcaneStaff.STAFF));
        return player;
    }

    private static void aim(ServerPlayer player, Vec3 target) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target);
    }

    private static void remove(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    private static void finish(GameTestHelper test, ServerPlayer... players) {
        for (ServerPlayer player : players) remove(player);
        test.succeed();
    }
}
