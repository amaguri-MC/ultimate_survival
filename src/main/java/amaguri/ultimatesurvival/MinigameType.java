package amaguri.ultimatesurvival;

/** ミニゲームの種類。minMillis はこれより早い「成功」を不正として失敗扱いにする下限。 */
public enum MinigameType {
	KNAP("打ち欠き", 2500),
	TWIST("撚る", 3000),
	LASH("縛る", 2500),
	SPLIT("薪割り", 1200),
	CARVE("削る", 3000),
	STRIKE("火打ち", 1000),
	BLOW("吹く", 3000),
	DRILL("弓きり", 4000),
	KNEAD("こねる", 3000),
	LAYER("重ねる", 1500),
	SHARPEN("研ぐ", 3000),
	BATON("バトニング", 1500),
	FIRELAY("薪組み", 3000);

	public final String jaName;
	public final int minMillis;

	MinigameType(String jaName, int minMillis) {
		this.jaName = jaName;
		this.minMillis = minMillis;
	}

	public static MinigameType byName(String name) {
		try {
			return valueOf(name);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
