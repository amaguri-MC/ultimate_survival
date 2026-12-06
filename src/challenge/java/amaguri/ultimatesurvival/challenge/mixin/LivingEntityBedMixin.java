package amaguri.ultimatesurvival.challenge.mixin;

import amaguri.ultimatesurvival.UsBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 眠っている場所が寝床（BedBlock ではない）でも、起こされずに眠り続けられるようにする。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityBedMixin {
	@Inject(method = "checkBedExists", at = @At("HEAD"), cancellable = true)
	private void us$leafBedExists(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		BlockPos pos = self.getSleepingPos().orElse(null);
		if (pos != null && self.level().getBlockState(pos).getBlock() == UsBlocks.LEAF_BED) cir.setReturnValue(true);
	}
}
