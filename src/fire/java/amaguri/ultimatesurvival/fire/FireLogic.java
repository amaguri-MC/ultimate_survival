package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.UsConfig;

/** 火起こしの純粋な計算（MC に依存しない。FireTests で確かめる）。 */
public final class FireLogic {
	/** 組んだ焚き火を壊したときに返る材料（fire 担当の暫定値）。 */
	public static final int REFUND_FIREWOOD = 2;
	public static final int REFUND_KINDLING = 1;
	/** 燃料の減算を行う間隔（tick）。 */
	public static final int FUEL_STEP = 20;

	private FireLogic() {}

	/** FIRELAY の score（0=ティピー、1=井桁）から型を決める。true=ティピー。 */
	public static boolean isTeepee(float score) {
		return score < 0.5f;
	}

	/** 火打ちの着火率（%）。晴れ30／雨10、ティピーは+10。 */
	public static int catchPercent(boolean rain, boolean teepee) {
		int base = rain ? UsConfig.STRIKE_CATCH_PERCENT_RAIN : UsConfig.STRIKE_CATCH_PERCENT;
		return base + (teepee ? UsConfig.TEEPEE_CATCH_BONUS : 0);
	}

	/** 火打ちの難易度。基本＋なまくら＋雨。 */
	public static float strikeDifficulty(boolean dull, boolean rain) {
		return UsConfig.BASE_DIFFICULTY
			+ (dull ? UsConfig.DULL_DIFFICULTY_BONUS : 0f)
			+ (rain ? UsConfig.RAIN_STRIKE_DIFFICULTY_BONUS : 0f);
	}

	/** ナイフを使うミニゲームの難易度（基本＋なまくら）。 */
	public static float knifeDifficulty(boolean dull) {
		return UsConfig.BASE_DIFFICULTY + (dull ? UsConfig.DULL_DIFFICULTY_BONUS : 0f);
	}

	/** 点火時の燃料（tick）。 */
	public static int startFuel(boolean teepee) {
		return teepee ? UsConfig.FUEL_START_TEEPEE : UsConfig.FUEL_START_CABIN;
	}

	/** 薪をくべたあとの燃料（最大でも FUEL_MAX）。 */
	public static int addFuel(int current) {
		return Math.min(UsConfig.FUEL_MAX, Math.max(0, current) + UsConfig.FUEL_PER_FIREWOOD);
	}

	public static boolean isFuelFull(int current) {
		return current >= UsConfig.FUEL_MAX;
	}

	/** elapsed tick ぶん燃やした後の燃料。雨で空が見えるなら FUEL_RAIN_MULT 倍で減る。0 未満にはならない。 */
	public static int burn(int fuel, int elapsed, boolean rainExposed) {
		long loss = (long) elapsed * (rainExposed ? UsConfig.FUEL_RAIN_MULT : 1);
		return (int) Math.max(0L, fuel - loss);
	}

	/** 燃料の残りを「約N分」で表示するための分数（切り上げ）。 */
	public static int minutesLeft(int fuel) {
		return (fuel + 1199) / 1200;
	}

	/** 火種の期限（絶対 tick）。 */
	public static long emberExpiry(long now) {
		return now + UsConfig.EMBER_TICKS;
	}

	/**
	 * 火種の残り tick。0 以下なら消える。expiry が無い（-1）なら即消える。
	 * 古い予約が早く来ても、残りがあれば再予約するだけで誤って戻さない。
	 */
	public static long emberRemaining(long now, long expiry) {
		if (expiry < 0) return 0;
		return expiry - now;
	}
}
