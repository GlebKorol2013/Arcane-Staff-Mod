package io.github.arcanestaff;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ChickenClone extends Chicken implements BoundClone {
    private final CloneBond bond = new CloneBond();

    public ChickenClone(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
        eggTime = Integer.MAX_VALUE;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CloneMoveGoal(this, 1.1, false));
    }

    @Override public CloneBond bond() { return bond; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected int getBaseExperienceReward(ServerLevel level) { return 0; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.PASS; }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && !bond.beforeTick(this, server, Clones.Kind.CHICKEN)) return;
        super.tick();
    }
}
