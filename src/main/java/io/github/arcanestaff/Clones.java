package io.github.arcanestaff;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Clones {
    public static final int LIMIT = 3;
    public static final int LIFETIME_TICKS = 1500;
    public static final double AURA_RANGE = 10.0;
    static final double THREAT_RANGE = 14.0;

    public static final EntityType<ZombieClone> ZOMBIE = registerType("clone_zombie", ZombieClone::new,
            0.6F, 1.95F, 1.74F);
    public static final EntityType<ChickenClone> CHICKEN = registerType("clone_chicken", ChickenClone::new,
            0.4F, 0.7F, 0.644F);
    public static final EntityType<CreeperClone> CREEPER = registerType("clone_creeper", CreeperClone::new,
            0.6F, 1.7F, 1.445F);

    // Server-thread only. The clones are deliberately transient and don't serialize into chunks.
    private static final Map<UUID, Set<Mob>> ACTIVE = new HashMap<>();
    private static final int[] HEIGHTS = {0, 1, -1, 2, -2};
    private static final int[][] OFFSETS = {
            {0, 1}, {1, 0}, {0, -1}, {-1, 0}, {1, 1}, {1, -1}, {-1, -1}, {-1, 1},
            {0, 2}, {2, 0}, {0, -2}, {-2, 0}, {2, 1}, {2, -1}, {-2, 1}, {-2, -1},
            {1, 2}, {-1, 2}, {1, -2}, {-1, -2}
    };

    private Clones() {}

    public enum Kind { ZOMBIE, CHICKEN, CREEPER }
    private static final Kind[] KINDS = Kind.values();

    public static void register() {
        FabricDefaultAttributeRegistry.register(ZOMBIE, Zombie.createAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.16).add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0));
        FabricDefaultAttributeRegistry.register(CHICKEN, Chicken.createAttributes());
        FabricDefaultAttributeRegistry.register(CREEPER, Creeper.createAttributes());

        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (!(entity instanceof BoundClone clone)) return;
            UUID ownerId = clone.bond().ownerId();
            Set<Mob> active = ACTIVE.get(ownerId);
            if (active != null && active.remove(entity) && active.isEmpty()) ACTIVE.remove(ownerId);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Set<Mob> old = ACTIVE.remove(handler.player.getUUID());
            if (old != null) old.forEach(Entity::discard);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !(source.getDirectEntity() instanceof CreeperClone clone
                        && source.is(DamageTypeTags.IS_EXPLOSION) && isKin(clone.bond().ownerId(), victim)));
    }

    private static <T extends Mob> EntityType<T> registerType(String path, EntityType.EntityFactory<T> factory,
                                                              float width, float height, float eyeHeight) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ArcaneStaff.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(factory, MobCategory.CREATURE)
                .sized(width, height).eyeHeight(eyeHeight).clientTrackingRange(8).noLootTable().noSave().noSummon().build(key));
    }

    static boolean summon(ServerPlayer owner) {
        if (activeCount(owner) >= LIMIT) {
            Spellcasting.message(owner, "clone_limit");
            return false;
        }
        ServerLevel level = owner.level();
        Kind kind = KINDS[level.getRandom().nextInt(KINDS.length)];
        Mob mob = spawn(owner, kind);
        if (mob == null) {
            Spellcasting.message(owner, "no_space");
            return false;
        }
        level.playSound(null, mob.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.2F);
        owner.sendOverlayMessage(Component.translatable("message.arcane_staff.summoned", mob.getDisplayName()));
        return true;
    }

    // Kept separate from the random draw so each real entity can be tested deterministically.
    static Mob spawn(ServerPlayer owner, Kind kind) {
        if (!owner.isAlive() || owner.isSpectator() || activeCount(owner) >= LIMIT) return null;
        EntityType<? extends Mob> type = switch (kind) {
            case ZOMBIE -> ZOMBIE;
            case CHICKEN -> CHICKEN;
            case CREEPER -> CREEPER;
        };
        ServerLevel level = owner.level();
        Mob mob = type.create(level, EntitySpawnReason.TRIGGERED);
        if (!(mob instanceof BoundClone clone)) return null;
        Vec3 spot = safeSpot(level, owner, mob);
        if (spot == null) return null;
        clone.bond().bind(owner);
        mob.snapTo(spot.x(), spot.y(), spot.z(), owner.getYRot(), 0);
        mob.setCustomName(type.getDescription().copy().withColor(0xD7B4FF));
        mob.setCustomNameVisible(true);
        mob.setCanPickUpLoot(false);
        if (!level.addFreshEntity(mob)) return null;
        ACTIVE.computeIfAbsent(owner.getUUID(), ignored -> new LinkedHashSet<>()).add(mob);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x(), spot.y() + mob.getBbHeight() * 0.5, spot.z(),
                18, 0.28, mob.getBbHeight() * 0.32, 0.28, 0.07);
        return mob;
    }

    static int activeCount(ServerPlayer owner) {
        Set<Mob> active = ACTIVE.get(owner.getUUID());
        if (active == null) return 0;
        // Copy: discarding a clone calls ENTITY_UNLOAD, which may modify the live set.
        for (Mob mob : List.copyOf(active)) {
            if (!mob.isRemoved() && mob.level() != owner.level()) mob.discard();
        }
        active.removeIf(mob -> !mob.isAlive());
        if (active.isEmpty()) ACTIVE.remove(owner.getUUID());
        return active.size();
    }

    static boolean isKin(UUID ownerId, LivingEntity entity) {
        if (ownerId == null) return false;
        return ownerId.equals(entity.getUUID())
                || (entity instanceof BoundClone clone && ownerId.equals(clone.bond().ownerId()))
                || (entity instanceof OwnableEntity pet && pet.getOwnerReference() != null
                    && ownerId.equals(pet.getOwnerReference().getUUID()));
    }

    static Vec3 safeSpot(ServerLevel level, ServerPlayer owner, Mob mob) {
        BlockPos origin = owner.blockPosition();
        for (int dy : HEIGHTS) {
            for (int[] offset : OFFSETS) {
                BlockPos feet = origin.offset(offset[0], dy, offset[1]);
                if (!level.hasChunkAt(feet) || !level.isInWorldBounds(feet.below())
                        || !level.isInWorldBounds(feet.above(2))) continue;
                BlockPos floor = feet.below();
                BlockState floorState = level.getBlockState(floor);
                var shape = floorState.getCollisionShape(level, floor);
                if (shape.isEmpty() || floorState.is(Blocks.MAGMA_BLOCK) || floorState.is(Blocks.CACTUS)
                        || floorState.is(Blocks.CAMPFIRE) || floorState.is(Blocks.SOUL_CAMPFIRE)
                        || floorState.is(Blocks.POINTED_DRIPSTONE)) continue;
                double top = shape.max(Direction.Axis.Y);
                if (top > 1.0) continue; // Don't materialize allies on top of a fence.
                Vec3 spot = new Vec3(feet.getX() + 0.5, floor.getY() + top, feet.getZ() + 0.5);
                AABB bounds = mob.getDimensions(Pose.STANDING).makeBoundingBox(spot);
                if (!level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(mob, bounds)
                        || level.noCollision(mob, bounds.move(0.0, -0.05, 0.0)) || level.containsAnyLiquid(bounds)
                        || bounds.intersects(owner.getBoundingBox())
                        || !level.getEntities(mob, bounds, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty()) continue;
                if (BlockPos.betweenClosedStream(bounds).map(level::getBlockState).anyMatch(state ->
                        state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.POWDER_SNOW)
                                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE))) continue;
                return spot;
            }
        }
        return null;
    }
}
