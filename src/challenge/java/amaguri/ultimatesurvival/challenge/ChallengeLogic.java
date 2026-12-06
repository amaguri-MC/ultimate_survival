package amaguri.ultimatesurvival.challenge;

import amaguri.ultimatesurvival.Stats;
import amaguri.ultimatesurvival.UsConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** MC に依存しない計算（ゲームテストで確かめる）。 */
public final class ChallengeLogic {
	public static final int STATUS_NONE = 0, STATUS_RUNNING = 1, STATUS_ELIMINATED = 2, STATUS_CLEARED = 3;

	private ChallengeLogic() {}

	/** 開始時刻 start（時計の通算tick）から見た今日が何日目か。開始前でも1。 */
	public static int dayOf(long now, long start) {
		if (now < start) return 1;
		long d = (now - start) / UsConfig.DAY_TICKS + 1;
		return (int) Math.min(d, Integer.MAX_VALUE);
	}

	/** 開始から days 日経った（days+1日目の朝になった）か。 */
	public static boolean isCleared(long now, long start, int days) {
		return dayOf(now, start) > days;
	}

	/** 今日の進み 0〜1（時計の0 = 朝6時が0）。 */
	public static float dayFraction(long now) {
		return Math.floorMod(now, (long) UsConfig.DAY_TICKS) / (float) UsConfig.DAY_TICKS;
	}

	/** n日目が始まる通算tick。 */
	public static long timeForDay(long start, int n) {
		return start + (long) (Math.max(1, n) - 1) * UsConfig.DAY_TICKS;
	}

	/** 現在時刻を含む日の「朝（START_TIME_OF_DAY）」の通算tick。 */
	public static long startTimeFor(long now) {
		return Math.floorDiv(now, (long) UsConfig.DAY_TICKS) * UsConfig.DAY_TICKS + UsConfig.START_TIME_OF_DAY;
	}

	/** 日が変わったときに出すテロップの本文。出さないなら null。 */
	public static String dayTelop(int day, int maxDay) {
		if (day <= 1 || day > maxDay) return null;
		return day == maxDay ? "最終日！" : "DAY " + day + " 突入！";
	}

	/** 全員が終わった（挑戦中が0人）か。 */
	public static boolean allDone(Iterable<Integer> statuses) {
		for (int s : statuses) if (s == STATUS_RUNNING) return false;
		return true;
	}

	public static List<String> resultLabels() {
		return List.of("到達日", "飲んだ回数", "腹痛", "熱中症", "低体温", "起こした火", "ミニゲーム成功");
	}

	/** resultLabels と同じ順の値。 */
	public static List<String> resultValues(int dayReached, int maxDay, Map<String, Integer> stats) {
		List<String> v = new ArrayList<>();
		v.add(Math.min(dayReached, maxDay) + " / " + maxDay + "日");
		v.add(stats.getOrDefault(Stats.WATER_DRUNK, 0) + "回");
		v.add(stats.getOrDefault(Stats.STOMACH, 0) + "回");
		v.add(stats.getOrDefault(Stats.HEATSTROKE, 0) + "回");
		v.add(stats.getOrDefault(Stats.HYPOTHERMIA, 0) + "回");
		v.add(stats.getOrDefault(Stats.FIRES_LIT, 0) + "回");
		v.add(stats.getOrDefault(Stats.MINIGAMES_WON, 0) + "回");
		return v;
	}
}
