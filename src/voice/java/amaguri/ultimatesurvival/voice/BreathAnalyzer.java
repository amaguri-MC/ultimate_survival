package amaguri.ultimatesurvival.voice;

/**
 * 息の解析（MC 非依存の純粋クラス）。48kHz・960サンプル（20ms）ごとに
 * RMS(dBFS)・ゼロ交差率・周期性（80〜400Hz の自己相関の最大値）を出し、level(0〜1) と breath を決める。
 * 息＝雑音っぽい音（ゼロ交差率が高く、声の高さの周期性が弱い）。しゃべり声・歌は breath=false。
 */
public final class BreathAnalyzer {
	// ---- しきい値（調整用。/usvoice で実測して合わせる）----
	public static final int SAMPLE_RATE = 48000;
	public static final int FRAME_SAMPLES = 960;
	/** この dBFS 以下は level 0。 */
	public static final float DB_MIN = -50f;
	/** この dBFS 以上は level 1。 */
	public static final float DB_MAX = -15f;
	/** 息と見なす最小のゼロ交差率（1サンプルあたりの符号反転の割合。白色雑音は約0.5、声は約0.02〜0.1）。 */
	public static final float ZCR_MIN = 0.15f;
	/** 息と見なす最大の周期性（0〜1。正弦波・母音は0.8以上、雑音は0.1前後）。 */
	public static final float PERIODICITY_MAX = 0.5f;
	/** 周期性を探す声の高さの範囲。 */
	public static final int PITCH_MIN_HZ = 80;
	public static final int PITCH_MAX_HZ = 400;

	private BreathAnalyzer() {}

	/** 1フレームぶんの解析結果。 */
	public record Frame(float rmsDb, float zcr, float periodicity, float level, boolean breath) {
		public static final Frame SILENT = new Frame(-120f, 0f, 0f, 0f, false);
	}

	/** dBFS → level（0〜1）。 */
	public static float levelOf(float rmsDb) {
		float v = (rmsDb - DB_MIN) / (DB_MAX - DB_MIN);
		return v < 0f ? 0f : Math.min(v, 1f);
	}

	/** pcm の先頭 FRAME_SAMPLES サンプル（足りなければある分）を解析する。 */
	public static Frame analyze(short[] pcm) {
		return analyze(pcm, 0, Math.min(pcm.length, FRAME_SAMPLES));
	}

	public static Frame analyze(short[] pcm, int off, int len) {
		if (len <= 1) return Frame.SILENT;
		float[] x = new float[len];
		double energy = 0;
		for (int i = 0; i < len; i++) {
			x[i] = pcm[off + i] / 32768f;
			energy += (double) x[i] * x[i];
		}
		float rms = (float) Math.sqrt(energy / len);
		float db = 20f * (float) Math.log10(Math.max(rms, 1e-6f));
		float level = levelOf(db);
		if (energy <= 1e-12) return new Frame(db, 0f, 0f, 0f, false);
		// ゼロ交差率
		int cross = 0;
		for (int i = 1; i < len; i++) {
			if ((x[i - 1] >= 0f) != (x[i] >= 0f)) cross++;
		}
		float zcr = cross / (float) (len - 1);
		float per = periodicity(x);
		boolean breath = db > DB_MIN && zcr >= ZCR_MIN && per <= PERIODICITY_MAX;
		return new Frame(db, zcr, per, level, breath);
	}

	/** 正規化自己相関の、80〜400Hz に対応するラグでの最大値（0〜1）。 */
	static float periodicity(float[] x) {
		int len = x.length;
		int lagMin = SAMPLE_RATE / PITCH_MAX_HZ;
		int lagMax = Math.min(SAMPLE_RATE / PITCH_MIN_HZ, len - 2);
		if (lagMax < lagMin) return 0f;
		// 二乗の累積和（重なり部分のエネルギーを O(1) で出す）
		double[] cum = new double[len + 1];
		for (int i = 0; i < len; i++) cum[i + 1] = cum[i] + (double) x[i] * x[i];
		double best = 0;
		for (int lag = lagMin; lag <= lagMax; lag++) {
			int n = len - lag;
			double dot = 0;
			for (int i = 0; i < n; i++) dot += (double) x[i] * x[i + lag];
			double e1 = cum[n];
			double e2 = cum[len] - cum[lag];
			double d = Math.sqrt(e1 * e2);
			if (d <= 1e-12) continue;
			double r = dot / d;
			if (r > best) best = r;
		}
		return (float) Math.max(0.0, Math.min(1.0, best));
	}
}
