package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.UsConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: fire のゲームテスト（CI の runGametest で走る）。 */
public class FireTests {
	private static void check(boolean cond, String msg) {
		if (!cond) throw new IllegalStateException("FireTests: " + msg);
	}

	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}

	@GameTest
	public void fuelMath(GameTestHelper h) {
		check(FireLogic.startFuel(true) == UsConfig.FUEL_START_TEEPEE, "teepee fuel");
		check(FireLogic.startFuel(false) == UsConfig.FUEL_START_CABIN, "cabin fuel");
		check(FireLogic.burn(100, 20, false) == 80, "burn clear");
		check(FireLogic.burn(100, 20, true) == 100 - 20 * UsConfig.FUEL_RAIN_MULT, "burn rain");
		check(FireLogic.burn(10, 20, true) == 0, "burn floor");
		check(FireLogic.addFuel(0) == UsConfig.FUEL_PER_FIREWOOD, "add from 0");
		check(FireLogic.addFuel(UsConfig.FUEL_MAX - 10) == UsConfig.FUEL_MAX, "add capped");
		check(FireLogic.isFuelFull(UsConfig.FUEL_MAX), "full");
		check(!FireLogic.isFuelFull(UsConfig.FUEL_MAX - 1), "not full");
		check(FireLogic.minutesLeft(UsConfig.FUEL_START_TEEPEE) == 3, "minutes");
		h.succeed();
	}

	@GameTest
	public void strikeNumbers(GameTestHelper h) {
		check(FireLogic.catchPercent(false, false) == 30, "clear");
		check(FireLogic.catchPercent(true, false) == 10, "rain");
		check(FireLogic.catchPercent(false, true) == 40, "clear teepee");
		check(FireLogic.catchPercent(true, true) == 20, "rain teepee");
		check(Math.abs(FireLogic.strikeDifficulty(false, false) - 0.3f) < 1e-5f, "base diff");
		check(Math.abs(FireLogic.strikeDifficulty(true, true) - 0.9f) < 1e-5f, "dull+rain diff");
		h.succeed();
	}

	@GameTest
	public void emberStages(GameTestHelper h) {
		long exp = FireLogic.emberExpiry(1000);
		check(exp == 1000 + UsConfig.EMBER_TICKS, "expiry");
		// 古い予約が早く来ても、期限前なら戻さない
		check(FireLogic.emberRemaining(1100, exp) > 0, "stale tick must not expire");
		check(FireLogic.emberRemaining(exp, exp) <= 0, "expires at deadline");
		check(FireLogic.emberRemaining(exp + 5, exp) <= 0, "expired after");
		check(FireLogic.emberRemaining(1000, -1) <= 0, "missing record expires");
		check(FireLogic.isTeepee(0f) && !FireLogic.isTeepee(1f), "style from score");
		h.succeed();
	}
}
