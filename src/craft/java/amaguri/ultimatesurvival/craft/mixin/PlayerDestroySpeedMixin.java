package amaguri.ultimatesurvival.craft.mixin;

import amaguri.ultimatesurvival.craft.Gather;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 原木は斧以外では掘り速度0（壊れない）。クライアント・サーバー両方で効く。 */
@Mixin(Player.class)
public abstract class PlayerDestroySpeedMixin {
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void us$noLogChopping(BlockState state, CallbackInfoReturnable<Float> cir) {
		if (Gather.cannotBreakLog((Player) (Object) this, state)) cir.setReturnValue(0.0F);
	}
}
