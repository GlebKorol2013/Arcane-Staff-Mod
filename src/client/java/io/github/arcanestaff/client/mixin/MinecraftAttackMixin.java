package io.github.arcanestaff.client.mixin;

import io.github.arcanestaff.client.ArcaneStaffClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftAttackMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void arcaneStaff$castInsteadOfAttack(CallbackInfoReturnable<Boolean> result) {
        Minecraft client = (Minecraft) (Object) this;
        if (ArcaneStaffClient.replacesAttack(client)) {
            ArcaneStaffClient.castFromAttack(client);
            result.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void arcaneStaff$doNotMineWhileCasting(boolean held, CallbackInfo info) {
        Minecraft client = (Minecraft) (Object) this;
        if (held && ArcaneStaffClient.replacesAttack(client)) {
            if (client.gameMode != null) client.gameMode.stopDestroyBlock();
            info.cancel();
        }
    }
}
