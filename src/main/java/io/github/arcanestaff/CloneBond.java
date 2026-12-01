package io.github.arcanestaff;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class CloneBond {
    private static final double THREAT_SQUARED = Clones.THREAT_RANGE * Clones.THREAT_RANGE;
    private static final double RECALL_SQUARED = 20.0 * 20.0;
    private UUID ownerId;
    private int age;

    void bind(ServerPlayer owner) { ownerId = owner.getUUID(); }
    public UUID ownerId() { return ownerId; }

    ServerPlayer owner(ServerLevel level) {
        if (ownerId == null) return null;
        return level.getPlayerByUUID(ownerId) instanceof ServerPlayer player && player.isAlive()
                && !player.isRemoved() && !player.isSpectator() && player.level() == level ? player : null;
    }

    boolean beforeTick(PathfinderMob mob, ServerLevel level, Clones.Kind kind) {
        ServerPlayer owner = owner(level);
        if (owner == null || ++age >= Clones.LIFETIME_TICKS) {
            mob.discard();
            return false;
        }
        if (age % 10 == 1 && mob.distanceToSqr(owner) > RECALL_SQUARED) {
            Vec3 spot = Clones.safeSpot(level, owner, mob);
            if (spot != null) {
                mob.getNavigation().stop();
                mob.setTarget(null);
                if (mob instanceof CreeperClone creeper) creeper.setSwellDir(-1);
                mob.teleportTo(spot.x(), spot.y(), spot.z());
                mob.setDeltaMovement(Vec3.ZERO);
                mob.resetFallDistance();
            }
        }
        if (kind == Clones.Kind.CHICKEN) {
            if (age % 20 == 1 && mob.isAlive() && mob.distanceToSqr(owner) <= Clones.AURA_RANGE * Clones.AURA_RANGE) {
                owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, true), mob);
            }
            return true;
        }
        if (mob.getTarget() != null && !validThreat(mob, owner, mob.getTarget())) mob.setTarget(null);
        if (age % 8 == 1) {
            LivingEntity current = mob.getTarget();
            // Let the vanilla fuse finish against the selected threat instead of changing while it is swelling.
            if (!(mob instanceof CreeperClone creeper && creeper.getSwellDir() > 0 && current != null
                    && current == creeper.getFuseTarget() && mob.distanceToSqr(current) <= 49.0
                    && mob.getSensing().hasLineOfSight(current))) {
                mob.setTarget(findThreat(mob, level, owner, kind == Clones.Kind.ZOMBIE));
            }
        }
        return true;
    }

    private static LivingEntity findThreat(PathfinderMob mob, ServerLevel level, ServerPlayer owner, boolean protectFirst) {
        LivingEntity attacker = owner.getLastHurtByMob();
        if (protectFirst && attacker != null && validThreat(mob, owner, attacker)
                && mob.getSensing().hasLineOfSight(attacker) && recentAttacker(owner, attacker)) return attacker;
        LivingEntity best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class,
                mob.getBoundingBox().inflate(Clones.THREAT_RANGE), e -> validThreat(mob, owner, e))) {
            double candidateDistance = mob.distanceToSqr(candidate);
            if (candidateDistance < distance && mob.getSensing().hasLineOfSight(candidate)) {
                best = candidate;
                distance = candidateDistance;
            }
        }
        return best;
    }

    private static boolean validThreat(PathfinderMob mob, ServerPlayer owner, LivingEntity candidate) {
        if (candidate == mob || candidate instanceof Player || candidate instanceof BoundClone || !candidate.isAlive()
                || candidate.isSpectator() || mob.distanceToSqr(candidate) > THREAT_SQUARED
                || owner.distanceToSqr(candidate) > THREAT_SQUARED || candidate.isAlliedTo(owner) || !mob.canAttack(candidate)
                || (candidate instanceof OwnableEntity pet && pet.getOwnerReference() != null)) return false;
        return (candidate instanceof Enemy && !(candidate instanceof NeutralMob))
                || (candidate instanceof Mob attacker && attacker.getTarget() == owner) || recentAttacker(owner, candidate);
    }

    private static boolean recentAttacker(ServerPlayer owner, LivingEntity entity) {
        return owner.getLastHurtByMob() == entity && owner.tickCount - owner.getLastHurtByMobTimestamp() <= 160;
    }
}
