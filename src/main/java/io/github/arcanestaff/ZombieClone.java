package io.github.arcanestaff;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ZombieClone extends Zombie implements BoundClone {
    private final CloneBond bond = new CloneBond();

    public ZombieClone(EntityType<? extends Zombie> type, Level level) { super(type, level); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(2, new CloneMoveGoal(this, 1.1, false));
    }

    @Override public CloneBond bond() { return bond; }
    @Override protected boolean isSunSensitive() { return false; }
    @Override protected boolean convertsInWater() { return false; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPreventingPlayerRest(ServerLevel level, Player player) { return false; }
    @Override protected int getBaseExperienceReward(ServerLevel level) { return 0; }
    @Override public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) { return true; }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && !bond.beforeTick(this, server, Clones.Kind.ZOMBIE)) return;
        super.tick();
    }
}
