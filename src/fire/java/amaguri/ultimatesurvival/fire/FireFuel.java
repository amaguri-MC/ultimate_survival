package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.UsBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 点火中の焚き火の燃料を 1 秒ごとに減らす。尽きたら lit=false。 */
public final class FireFuel {
	private FireFuel() {}

	public static void tick(ServerLevel level) {
		if (level.getGameTime() % FireLogic.FUEL_STEP != 0) return;
		FireData data = FireData.get(level);
		for (long key : data.fuelKeys()) {
			BlockPos pos = BlockPos.of(key);
			if (!level.isLoaded(pos)) continue;
			BlockState s = level.getBlockState(pos);
			if (!s.is(Blocks.CAMPFIRE) || !s.getValue(CampfireBlock.LIT)) {
				data.removeFuel(pos);
				continue;
			}
			int next = FireLogic.burn(data.getFuel(pos), FireLogic.FUEL_STEP, FireInteractions.rainExposed(level, pos));
			if (next > 0) {
				data.setFuel(pos, next);
				continue;
			}
			data.removeFuel(pos);
			level.setBlock(pos, s.setValue(CampfireBlock.LIT, false), 3);
			level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.0f);
			level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.02);
		}
		// 壊されて残った火種の記録を掃除
		for (long key : data.emberKeys()) {
			BlockPos pos = BlockPos.of(key);
			if (level.isLoaded(pos) && !level.getBlockState(pos).is(UsBlocks.FIRE_PIT)) data.removeEmber(pos);
		}
	}
}
