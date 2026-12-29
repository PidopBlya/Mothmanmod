package com.mothman.fabric.mixin;

import com.mothman.Hooks;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "wantsToStopRiding", at = @At("RETURN"), cancellable = true)
    private void mothman$hold(CallbackInfoReturnable<Boolean> info) {
        Player self = (Player) (Object) this;
        if (info.getReturnValueZ() && self.getVehicle() != null && Hooks.blockDismount(self, self.getVehicle()))
            info.setReturnValue(false);
    }
}
