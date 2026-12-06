package amaguri.ultimatesurvival.challenge;

import amaguri.ultimatesurvival.Stats;
import amaguri.ultimatesurvival.UsConfig;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

/** 担当: challenge のゲームテスト（CI の runGametest で走る）。純粋関数の確認が中心。 */
public class ChallengeTests {
	private static void check(GameTestHelper h, boolean ok, String msg) {
		if (!ok) h.fail(Component.literal(msg));
	}

	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}

	@GameTest
	public void dayCalculation(GameTestHelper h) {
		long s = UsConfig.START_TIME_OF_DAY;
		check(h, ChallengeLogic.dayOf(s, s) == 1, "開始直後は1日目");
		check(h, ChallengeLogic.dayOf(s + UsConfig.DAY_TICKS - 1, s) == 1, "24000tick手前は1日目");
		check(h, ChallengeLogic.dayOf(s + UsConfig.DAY_TICKS, s) == 2, "24000tickで2日目");
		check(h, ChallengeLogic.dayOf(s + 6L * UsConfig.DAY_TICKS, s) == 7, "6日後は7日目");
		check(h, ChallengeLogic.dayOf(s - 5, s) == 1, "開始前でも1日目");
		h.succeed();
	}

	@GameTest
	public void clearJudgement(GameTestHelper h) {
		long s = UsConfig.START_TIME_OF_DAY;
		int days = UsConfig.CHALLENGE_DAYS;
		check(h, !ChallengeLogic.isCleared(s + days * (long) UsConfig.DAY_TICKS - 1, s, days), "7日目の終わりまではクリアではない");
		check(h, ChallengeLogic.isCleared(s + days * (long) UsConfig.DAY_TICKS, s, days), "8日目の朝でクリア");
		check(h, ChallengeLogic.timeForDay(s, days + 1) == s + days * (long) UsConfig.DAY_TICKS, "timeForDay");
		h.succeed();
	}

	@GameTest
	public void dayFractionAndStart(GameTestHelper h) {
		check(h, ChallengeLogic.dayFraction(0) == 0f, "時計0（朝6時）は0");
		check(h, Math.abs(ChallengeLogic.dayFraction(12000) - 0.5f) < 1e-6f, "12000は0.5");
		check(h, ChallengeLogic.dayFraction(UsConfig.DAY_TICKS * 3L) == 0f, "日をまたいで0に戻る");
		check(h, ChallengeLogic.startTimeFor(50000) == 48000 + UsConfig.START_TIME_OF_DAY, "開始時刻は同じ日の朝");
		h.succeed();
	}

	@GameTest
	public void telopAndDone(GameTestHelper h) {
		int max = UsConfig.CHALLENGE_DAYS;
		check(h, ChallengeLogic.dayTelop(1, max) == null, "1日目は通常テロップなし");
		check(h, "DAY 2 突入！".equals(ChallengeLogic.dayTelop(2, max)), "2日目");
		check(h, "最終日！".equals(ChallengeLogic.dayTelop(max, max)), "最終日");
		check(h, ChallengeLogic.dayTelop(max + 1, max) == null, "クリア後は出さない");
		check(h, !ChallengeLogic.allDone(List.of(ChallengeLogic.STATUS_CLEARED, ChallengeLogic.STATUS_RUNNING)), "挑戦中がいれば終わっていない");
		check(h, ChallengeLogic.allDone(List.of(ChallengeLogic.STATUS_CLEARED, ChallengeLogic.STATUS_ELIMINATED)), "全員終了");
		h.succeed();
	}

	@GameTest
	public void resultLists(GameTestHelper h) {
		List<String> labels = ChallengeLogic.resultLabels();
		List<String> values = ChallengeLogic.resultValues(9, 7, Map.of(Stats.WATER_DRUNK, 12, Stats.FIRES_LIT, 2));
		check(h, labels.size() == values.size(), "labels と values は同じ長さ");
		check(h, values.get(0).startsWith("7 /"), "到達日は最大日数でそろえる");
		check(h, "12回".equals(values.get(1)) && "2回".equals(values.get(5)) && "0回".equals(values.get(2)), "各値");
		h.succeed();
	}
}
