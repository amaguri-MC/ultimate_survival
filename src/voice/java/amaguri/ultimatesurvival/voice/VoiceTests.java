package amaguri.ultimatesurvival.voice;

import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: voice のゲームテスト。BreathAnalyzer は MC 非依存なので、音を作って判定を確かめる。 */
public class VoiceTests {
	private static short[] whiteNoise() {
		Random r = new Random(1234);
		short[] s = new short[BreathAnalyzer.FRAME_SAMPLES];
		for (int i = 0; i < s.length; i++) s[i] = (short) (r.nextInt(16001) - 8000);
		return s;
	}

	private static short[] sine(double hz) {
		short[] s = new short[BreathAnalyzer.FRAME_SAMPLES];
		for (int i = 0; i < s.length; i++) s[i] = (short) (8000 * Math.sin(2 * Math.PI * hz * i / BreathAnalyzer.SAMPLE_RATE));
		return s;
	}

	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}

	@GameTest
	public void whiteNoiseIsBreath(GameTestHelper h) {
		BreathAnalyzer.Frame f = BreathAnalyzer.analyze(whiteNoise());
		h.assertTrue(f.breath(), "白色雑音は breath=true のはず: " + f);
		h.assertTrue(f.level() > 0.5f, "白色雑音の level が小さすぎる: " + f);
		h.succeed();
	}

	@GameTest
	public void sineIsNotBreath(GameTestHelper h) {
		BreathAnalyzer.Frame f = BreathAnalyzer.analyze(sine(200));
		h.assertTrue(!f.breath(), "200Hz の正弦波（声のかわり）は breath=false のはず: " + f);
		h.succeed();
	}

	@GameTest
	public void silenceIsZero(GameTestHelper h) {
		BreathAnalyzer.Frame f = BreathAnalyzer.analyze(new short[BreathAnalyzer.FRAME_SAMPLES]);
		h.assertTrue(f.level() == 0f, "無音は level 0 のはず: " + f);
		h.assertTrue(!f.breath(), "無音は breath=false のはず: " + f);
		h.succeed();
	}

	@GameTest
	public void aggregatorReportsEvery100ms(GameTestHelper h) {
		BreathAggregator a = new BreathAggregator();
		BreathAggregator.Report out = null;
		for (int i = 0; i < BreathAggregator.FRAMES_PER_REPORT; i++) {
			h.assertTrue(out == null, "100ms 未満で報告が出た");
			out = a.feed(whiteNoise());
		}
		h.assertTrue(out != null && out.breath() && out.level() > 0.5f, "白色雑音の100ms平均が息にならない");
		h.succeed();
	}
}
