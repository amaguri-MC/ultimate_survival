package amaguri.ultimatesurvival.body;

import amaguri.ultimatesurvival.BodyState;
import amaguri.ultimatesurvival.UsConfig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** MC の世界に依存しない計算（渇き倍率・体温変化量・段階）。ゲームテストで確かめる。 */
public final class BodyLogic {
	private BodyLogic() {}

	/** 体温変化量の入力（1秒ぶん）。 */
	public record TempEnv(boolean sky, boolean day, boolean rain, float biomeTemp, boolean wet, boolean inWater,
		int leatherPieces, boolean hat, float thirst, boolean nearFire) {}

	/** 1tick あたりの渇きの減り。 */
	public static float thirstDrainPerTick(boolean sprinting, float temp, boolean stomach, boolean heatstroke) {
		float m = 1f;
		if (sprinting) m *= UsConfig.THIRST_SPRINT_MULT;
		if (temp >= UsConfig.STAGE1) m *= UsConfig.THIRST_HOT_MULT;
		if (stomach) m *= UsConfig.THIRST_STOMACH_MULT;
		if (heatstroke) m *= UsConfig.THIRST_HEATSTROKE_MULT;
		return UsConfig.THIRST_DRAIN_PER_TICK * m;
	}

	/** 1秒ぶんの体温（暑さ・寒さ・屋根の下・水中・焚き火）。結果は -100〜+100。 */
	public static float tempNext(float temp, TempEnv e) {
		boolean coldBiome = e.biomeTemp < UsConfig.COLD_BIOME_TEMP;
		float coldRate = 0f;
		float heatRate = 0f;
		if (e.sky && !e.day) {
			coldRate = UsConfig.COLD_NIGHT_PER_SEC * (coldBiome ? UsConfig.COLD_BIOME_NIGHT_MULT : 1f);
		} else if (e.sky && e.day && coldBiome) {
			coldRate = UsConfig.COLD_BIOME_DAY_PER_SEC;
		} else if (e.sky && e.day && !e.rain) {
			heatRate = UsConfig.HEAT_PER_SEC;
			if (e.biomeTemp >= UsConfig.HOT_BIOME_TEMP) heatRate *= UsConfig.HEAT_HOT_BIOME_MULT;
			else if (e.biomeTemp >= UsConfig.WARM_BIOME_TEMP) heatRate *= UsConfig.HEAT_WARM_BIOME_MULT;
			if (e.hat) heatRate *= UsConfig.HEAT_HAT_MULT;
			if (e.thirst < UsConfig.HEAT_THIRSTY_BELOW) heatRate *= UsConfig.HEAT_THIRSTY_MULT;
		}

		float t = temp;
		if (coldRate > 0f) {
			if (e.rain && e.sky) coldRate *= UsConfig.COLD_RAIN_MULT;
			if (e.wet) coldRate *= UsConfig.COLD_WET_MULT;
			coldRate *= Math.max(0f, 1f - UsConfig.COLD_PER_LEATHER * e.leatherPieces);
			t -= coldRate;
		} else if (heatRate > 0f) {
			t += heatRate;
		} else {
			float r = UsConfig.TEMP_RECOVER_PER_SEC;
			if (t > 0f) t = Math.max(0f, t - r);
			else if (t < 0f) t = Math.min(0f, t + r);
		}
		if (e.inWater) t -= UsConfig.WATER_COOL_PER_SEC;
		if (e.nearFire && t < UsConfig.FIRE_WARM_CAP) t = Math.min(UsConfig.FIRE_WARM_CAP, t + UsConfig.FIRE_WARM_PER_SEC);
		return clampTemp(t);
	}

	public static float clampTemp(float t) {
		return Math.max(-UsConfig.TEMP_MAX, Math.min(UsConfig.TEMP_MAX, t));
	}

	/** 段階：+1暑い +2熱疲労 +3熱中症 / -1寒い -2低体温 -3重度の低体温 / 0ふつう。 */
	public static int stageOf(float temp) {
		if (temp >= UsConfig.STAGE3) return 3;
		if (temp >= UsConfig.STAGE2) return 2;
		if (temp >= UsConfig.STAGE1) return 1;
		if (temp <= -UsConfig.STAGE3) return -3;
		if (temp <= -UsConfig.STAGE2) return -2;
		if (temp <= -UsConfig.STAGE1) return -1;
		return 0;
	}

	/** 段階に対応する BodyState.FLAG_*（排他。0ならなし）。 */
	public static int stageFlag(int stage) {
		return switch (stage) {
			case 1 -> BodyState.FLAG_HOT;
			case 2 -> BodyState.FLAG_HEAT_FATIGUE;
			case 3 -> BodyState.FLAG_HEATSTROKE;
			case -1 -> BodyState.FLAG_COLD;
			case -2 -> BodyState.FLAG_HYPOTHERMIA;
			case -3 -> BodyState.FLAG_SEVERE_COLD;
			default -> 0;
		};
	}

	/** 腹痛（stomach）の延長。かかっていなければ新規。 */
	public static int stomachAfterInfect(int current) {
		if (current <= 0) return UsConfig.STOMACH_TICKS;
		return Math.min(UsConfig.STOMACH_MAX, current + UsConfig.STOMACH_EXTEND);
	}

	/** 生肉・生魚などを食べたときの腹痛確率（対象外は0）。 */
	public static float rawFoodSickChance(Item item) {
		if (item == Items.BEEF || item == Items.PORKCHOP || item == Items.MUTTON || item == Items.RABBIT) return UsConfig.SICK_RAW_MEAT;
		if (item == Items.CHICKEN) return UsConfig.SICK_RAW_CHICKEN;
		if (item == Items.COD || item == Items.SALMON) return UsConfig.SICK_RAW_FISH;
		if (item == Items.ROTTEN_FLESH) return UsConfig.SICK_ROTTEN;
		return 0f;
	}

	/** 水の種類ごとの腹痛確率。 */
	public static float waterSickChance(WaterPotItem.Kind kind) {
		return switch (kind) {
			case RAW -> UsConfig.SICK_RAW;
			case FILTERED -> UsConfig.SICK_FILTERED;
			case BOILED -> UsConfig.SICK_BOILED;
		};
	}
}
