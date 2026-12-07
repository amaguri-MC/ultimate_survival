package amaguri.ultimatesurvival.voice;

/**
 * PCM を 960サンプルごとに BreathAnalyzer へ通し、約100ms（5フレーム）ごとに平均する（MC・SVC 非依存）。
 * スレッド：呼び出し側が同期すること。
 */
public final class BreathAggregator {
	public static final int FRAMES_PER_REPORT = 5;

	/** 約100msの平均。level は平均、breath は過半数。 */
	public record Report(float level, boolean breath) {}

	private final short[] buf = new short[BreathAnalyzer.FRAME_SAMPLES];
	private int fill;
	private int frames;
	private float levelSum;
	private int breathVotes;
	private BreathAnalyzer.Frame last = BreathAnalyzer.Frame.SILENT;

	/** 直近の1フレーム（/usvoice 用）。 */
	public BreathAnalyzer.Frame last() {
		return last;
	}

	/** PCM を足す。100ms ぶん溜まったら Report を返す（まだなら null）。1回の呼び出しで複数溜まったら最後のもの。 */
	public Report feed(short[] pcm) {
		Report out = null;
		for (short s : pcm) {
			buf[fill++] = s;
			if (fill < buf.length) continue;
			fill = 0;
			last = BreathAnalyzer.analyze(buf);
			levelSum += last.level();
			if (last.breath()) breathVotes++;
			frames++;
			if (frames >= FRAMES_PER_REPORT) {
				out = new Report(levelSum / frames, breathVotes * 2 >= frames);
				frames = 0;
				levelSum = 0f;
				breathVotes = 0;
			}
		}
		return out;
	}

	/** 送信が途切れたとき（話し終わり）の掃除。 */
	public void reset() {
		fill = 0;
		frames = 0;
		levelSum = 0f;
		breathVotes = 0;
	}
}
