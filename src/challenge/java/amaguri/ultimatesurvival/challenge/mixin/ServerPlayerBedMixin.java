package amaguri.ultimatesurvival.challenge.mixin;

import amaguri.ultimatesurvival.UsBlocks;
import com.mojang.datafixers.util.Either;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * バニラの startSleepInBed は向き（FACING）を持つ BedBlock 前提。寝床（向き無し）のときだけ自前で眠らせる。
 * 眠った後の「全員寝たら朝」「朝になったら起きる」はバニラの処理（sleeping 状態のプレイヤー全般）にそのまま乗る。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerBedMixin {
	@Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
	private void us$sleepInLeafBed(BlockPos pos, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		ServerLevel level = self.level();
		if (level.getBlockState(pos).getBlock() != UsBlocks.LEAF_BED) return;

		if (self.isSleeping() || !self.isAlive()) {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
			return;
		}
		if (Math.abs(self.getX() - (pos.getX() + 0.5)) > 3.0 || Math.abs(self.getY() - pos.getY()) > 2.0
			|| Math.abs(self.getZ() - (pos.getZ() + 0.5)) > 3.0) {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.TOO_FAR_AWAY));
			return;
		}
		BlockPos above = pos.above();
		if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
			cir.setReturnValue(Either.left(Player.BedSleepingProblem.OBSTRUCTED));
			return;
		}
		List<Monster> monsters = level.getEntitiesOfClass(Monster.class,
			new AABB(pos.getX() - 8.0, pos.getY() - 5.0, pos.getZ() - 8.0, pos.getX() + 9.0, pos.getY() + 6.0, pos.getZ() + 9.0));
		for (Monster m : monsters) {
			if (m.isPreventingPlayerRest(level, self)) {
				cir.setReturnValue(Either.left(Player.BedSleepingProblem.NOT_SAFE));
				return;
			}
		}

		self.startSleeping(pos);
		self.setPos(pos.getX() + 0.5, pos.getY() + 0.3125, pos.getZ() + 0.5);
		level.updateSleepingPlayerList();
		cir.setReturnValue(Either.right(Unit.INSTANCE));
	}
}
