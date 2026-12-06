package amaguri.ultimatesurvival.craft;

import amaguri.ultimatesurvival.UsConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/** 担当: craft のゲームテスト（CI の runGametest で走る）。 */
public class CraftTests {
	private static void check(boolean cond, String what) {
		if (!cond) throw new IllegalStateException("craft test failed: " + what);
	}

	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}

	@GameTest
	public void rollChance(GameTestHelper h) {
		check(CraftRules.roll(0.5f, 0.0f), "0.0 < 0.5");
		check(CraftRules.roll(0.5f, 0.49f), "0.49 < 0.5");
		check(!CraftRules.roll(0.5f, 0.5f), "0.5 !< 0.5");
		check(!CraftRules.roll(0.0f, 0.0f), "chance 0 never hits");
		check(CraftRules.roll(UsConfig.FLINT_FROM_GRAVEL, 0.34f), "flint 0.34");
		check(!CraftRules.roll(UsConfig.FLINT_FROM_GRAVEL, 0.35f), "flint 0.35");
		h.succeed();
	}

	@GameTest
	public void materials(GameTestHelper h) {
		check(CraftRules.hasEnough(3, UsConfig.TWIST_FIBERS), "3 fibers");
		check(!CraftRules.hasEnough(2, UsConfig.TWIST_FIBERS), "2 fibers");
		check(CraftRules.hasEnough(2, UsConfig.KNAP_PEBBLES), "2 pebbles");
		check(!CraftRules.hasEnough(1, UsConfig.KNAP_PEBBLES), "1 pebble");
		h.succeed();
	}

	@GameTest
	public void pickCooldown(GameTestHelper h) {
		check(CraftRules.cooldownReady(100, -1, UsConfig.PEBBLE_PICK_COOLDOWN), "first use");
		check(!CraftRules.cooldownReady(110, 100, UsConfig.PEBBLE_PICK_COOLDOWN), "10 ticks later");
		check(CraftRules.cooldownReady(120, 100, UsConfig.PEBBLE_PICK_COOLDOWN), "20 ticks later");
		check(CraftRules.cooldownReady(5, 100, UsConfig.PEBBLE_PICK_COOLDOWN), "clock went back");
		h.succeed();
	}

	@GameTest
	public void grassAndDifficulty(GameTestHelper h) {
		check(CraftRules.isGrassPlant(Blocks.SHORT_GRASS), "short grass");
		check(CraftRules.isGrassPlant(Blocks.LARGE_FERN), "large fern");
		check(!CraftRules.isGrassPlant(Blocks.STONE), "stone is not grass");
		check(Math.abs(CraftRules.carveDifficulty(false) - UsConfig.BASE_DIFFICULTY) < 1e-6f, "sharp difficulty");
		check(Math.abs(CraftRules.carveDifficulty(true) - 0.6f) < 1e-6f, "dull difficulty");
		check(CraftRules.isDullSharp(29) && !CraftRules.isDullSharp(30), "dull border");
		check(CraftRules.sharpLine(73).equals("切れ味 73/100"), "sharp line");
		h.succeed();
	}
}
