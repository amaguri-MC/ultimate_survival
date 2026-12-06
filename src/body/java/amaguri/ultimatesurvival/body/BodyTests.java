package amaguri.ultimatesurvival.body;

import amaguri.ultimatesurvival.UsConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

/** 担当: body のゲームテスト（CI の runGametest で走る）。MC の世界に触れない純粋関数の確認。 */
public class BodyTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}

	private static BodyLogic.TempEnv env(boolean sky, boolean day, boolean rain, float biome, boolean wet, int leather, boolean hat, float thirst) {
		return new BodyLogic.TempEnv(sky, day, rain, biome, wet, false, leather, hat, thirst, false);
	}

	/** 秒数 sec の間ずっと同じ環境にいたときの体温。 */
	private static float simulate(BodyLogic.TempEnv e, int sec, float start) {
		float t = start;
		for (int i = 0; i < sec; i++) t = BodyLogic.tempNext(t, e);
		return t;
	}

	@GameTest
	public void heatPlainsEightMinutes(GameTestHelper h) {
		BodyLogic.TempEnv e = env(true, true, false, 0.8f, false, 0, false, 100f);
		float at479 = simulate(e, 479, 0f);
		float at480 = simulate(e, 480, 0f);
		if (at479 >= 99.9f) { h.fail("平原で8分より前に+100になった: " + at479); return; }
		if (at480 < 99.9f) { h.fail("平原で8分で+100にならない: " + at480); return; }
		h.succeed();
	}

	@GameTest
	public void heatDesertThreeMinutes(GameTestHelper h) {
		BodyLogic.TempEnv e = env(true, true, false, 2.0f, false, 0, false, 100f);
		float at179 = simulate(e, 179, 0f);
		float at180 = simulate(e, 180, 0f);
		if (at179 >= 99.9f) { h.fail("砂漠で3分より前に+100になった: " + at179); return; }
		if (at180 < 99.9f) { h.fail("砂漠で3分で+100にならない: " + at180); return; }
		h.succeed();
	}

	@GameTest
	public void heatModifiers(GameTestHelper h) {
		float base = BodyLogic.tempNext(0f, env(true, true, false, 0.8f, false, 0, false, 100f));
		float hat = BodyLogic.tempNext(0f, env(true, true, false, 0.8f, false, 1, true, 100f));
		float thirsty = BodyLogic.tempNext(0f, env(true, true, false, 0.8f, false, 0, false, 10f));
		float warm = BodyLogic.tempNext(0f, env(true, true, false, 1.2f, false, 0, false, 100f));
		if (Math.abs(hat - base * 0.5f) > 1e-4f) { h.fail("革の帽子で×0.5にならない"); return; }
		if (Math.abs(thirsty - base * 1.5f) > 1e-4f) { h.fail("渇きで×1.5にならない"); return; }
		if (Math.abs(warm - base * 1.5f) > 1e-4f) { h.fail("気温1.0以上で×1.5にならない"); return; }
		if (BodyLogic.tempNext(0f, env(true, true, false, 0.8f, false, 0, false, 100f)) <= 0f) { h.fail("暑くならない"); return; }
		h.succeed();
	}

	@GameTest
	public void coldNightTenMinutes(GameTestHelper h) {
		BodyLogic.TempEnv e = env(true, false, false, 0.8f, false, 0, false, 100f);
		if (simulate(e, 600, 0f) > -99.9f) { h.fail("夜10分で-100にならない"); return; }
		// 革防具4つで寒さ-60%
		BodyLogic.TempEnv leather = env(true, false, false, 0.8f, false, 4, true, 100f);
		float d = BodyLogic.tempNext(0f, leather);
		if (Math.abs(d + UsConfig.COLD_NIGHT_PER_SEC * 0.4f) > 1e-4f) { h.fail("革防具4つで寒さ-60%にならない: " + d); return; }
		// 寒いバイオームの夜は×2
		float cold = BodyLogic.tempNext(0f, env(true, false, false, 0.0f, false, 0, false, 100f));
		if (Math.abs(cold + UsConfig.COLD_NIGHT_PER_SEC * 2f) > 1e-4f) { h.fail("寒いバイオームの夜が×2にならない"); return; }
		h.succeed();
	}

	@GameTest
	public void roofRecoversToZero(GameTestHelper h) {
		BodyLogic.TempEnv e = env(false, true, false, 0.8f, false, 0, false, 100f);
		float t = BodyLogic.tempNext(10f, e);
		if (Math.abs(t - 9.5f) > 1e-4f) { h.fail("屋根の下で0.5/秒戻らない: " + t); return; }
		if (BodyLogic.tempNext(0.2f, e) != 0f) { h.fail("0を通り越した"); return; }
		if (BodyLogic.tempNext(-10f, e) != -9.5f) { h.fail("負側も戻るはず"); return; }
		h.succeed();
	}

	@GameTest
	public void campfireWarmsUpToTwenty(GameTestHelper h) {
		BodyLogic.TempEnv e = new BodyLogic.TempEnv(false, false, false, 0.8f, false, false, 0, false, 100f, true);
		float t = simulate(e, 100, -50f);
		if (Math.abs(t - 20f) > 1e-3f) { h.fail("焚き火で+20止まりにならない: " + t); return; }
		h.succeed();
	}

	@GameTest
	public void stages(GameTestHelper h) {
		int[] want = {0, 0, 1, 1, 2, 2, 3};
		float[] in = {0f, 39.9f, 40f, 69.9f, 70f, 99.9f, 100f};
		for (int i = 0; i < in.length; i++) {
			if (BodyLogic.stageOf(in[i]) != want[i]) { h.fail("段階が違う: " + in[i]); return; }
			if (BodyLogic.stageOf(-in[i]) != -want[i]) { h.fail("寒い側の段階が違う: " + -in[i]); return; }
		}
		h.succeed();
	}

	@GameTest
	public void thirstMultipliers(GameTestHelper h) {
		float base = UsConfig.THIRST_DRAIN_PER_TICK;
		if (Math.abs(BodyLogic.thirstDrainPerTick(false, 0f, false, false) - base) > 1e-9f) { h.fail("基本"); return; }
		if (Math.abs(BodyLogic.thirstDrainPerTick(true, 0f, false, false) - base * 2f) > 1e-9f) { h.fail("走る×2"); return; }
		if (Math.abs(BodyLogic.thirstDrainPerTick(false, 40f, false, false) - base * 1.5f) > 1e-9f) { h.fail("体温40以上×1.5"); return; }
		if (Math.abs(BodyLogic.thirstDrainPerTick(false, 0f, true, false) - base * 3f) > 1e-9f) { h.fail("腹痛×3"); return; }
		if (Math.abs(BodyLogic.thirstDrainPerTick(false, 100f, false, true) - base * 3f) > 1e-7f) { h.fail("熱中症は1.5×2"); return; }
		// 満タンから約1日で0
		if (Math.abs(base * UsConfig.DAY_TICKS - UsConfig.THIRST_MAX) > 1e-3f) { h.fail("1日で0にならない"); return; }
		h.succeed();
	}

	@GameTest
	public void sickChances(GameTestHelper h) {
		if (BodyLogic.waterSickChance(WaterPotItem.Kind.RAW) != 0.60f) { h.fail("生水60%"); return; }
		if (BodyLogic.waterSickChance(WaterPotItem.Kind.FILTERED) != 0.30f) { h.fail("ろ過30%"); return; }
		if (BodyLogic.waterSickChance(WaterPotItem.Kind.BOILED) != 0f) { h.fail("煮沸0%"); return; }
		if (BodyLogic.rawFoodSickChance(Items.BEEF) != 0.70f) { h.fail("牛70%"); return; }
		if (BodyLogic.rawFoodSickChance(Items.CHICKEN) != 0.90f) { h.fail("鶏90%"); return; }
		if (BodyLogic.rawFoodSickChance(Items.SALMON) != 0.50f) { h.fail("鮭50%"); return; }
		if (BodyLogic.rawFoodSickChance(Items.ROTTEN_FLESH) != 1.00f) { h.fail("腐肉100%"); return; }
		if (BodyLogic.rawFoodSickChance(Items.BREAD) != 0f) { h.fail("パンは対象外"); return; }
		if (BodyLogic.stomachAfterInfect(0) != UsConfig.STOMACH_TICKS) { h.fail("腹痛5分"); return; }
		if (BodyLogic.stomachAfterInfect(UsConfig.STOMACH_TICKS) != UsConfig.STOMACH_TICKS + UsConfig.STOMACH_EXTEND) { h.fail("+2.5分"); return; }
		if (BodyLogic.stomachAfterInfect(UsConfig.STOMACH_MAX) != UsConfig.STOMACH_MAX) { h.fail("最大10分"); return; }
		h.succeed();
	}
}
