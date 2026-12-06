package amaguri.ultimatesurvival.bodyclient.mixin;

import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.client.ClientState;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 渇きが20未満ならダッシュ不可（開始させない・走っている最中なら止める）。 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSprintMixin {
	private boolean us$thirsty() {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (self.isCreative() || self.isSpectator()) return false;
		return ClientState.body.thirst() < UsConfig.THIRST_NO_SPRINT_BELOW;
	}

	@Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
	private void us$noStartWhenThirsty(CallbackInfoReturnable<Boolean> cir) {
		if (us$thirsty()) cir.setReturnValue(false);
	}

	@Inject(method = "shouldStopRunSprinting", at = @At("HEAD"), cancellable = true)
	private void us$stopWhenThirsty(CallbackInfoReturnable<Boolean> cir) {
		if (us$thirsty()) cir.setReturnValue(true);
	}
}
