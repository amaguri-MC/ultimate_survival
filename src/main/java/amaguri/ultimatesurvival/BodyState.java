package amaguri.ultimatesurvival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * プレイヤーの体の状態（永続・可変）。値の更新ロジックは body 担当だけが書く。
 * flags は FLAG_* のビット（毎秒 body が計算し直す）。
 */
public final class BodyState {
	public static final int FLAG_HOT = 1, FLAG_HEAT_FATIGUE = 2, FLAG_HEATSTROKE = 4;
	public static final int FLAG_COLD = 8, FLAG_HYPOTHERMIA = 16, FLAG_SEVERE_COLD = 32;
	public static final int FLAG_STOMACH = 64, FLAG_WET = 128, FLAG_NEAR_FIRE = 256, FLAG_THIRSTY = 512;

	public float thirst = UsConfig.THIRST_MAX;
	/** -100（凍える）〜 +100（熱中症）、0がふつう。 */
	public float temp = 0f;
	public int stomachTicks = 0;
	public int flags = 0;
	/** body 担当が自由に使うタイマー（ダメージ間隔など）。 */
	public int timerA = 0, timerB = 0, timerC = 0;

	public static final Codec<BodyState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.FLOAT.fieldOf("thirst").forGetter(b -> b.thirst),
		Codec.FLOAT.fieldOf("temp").forGetter(b -> b.temp),
		Codec.INT.fieldOf("stomach").forGetter(b -> b.stomachTicks)
	).apply(i, BodyState::of));

	private static BodyState of(float thirst, float temp, int stomach) {
		BodyState b = new BodyState();
		b.thirst = thirst;
		b.temp = temp;
		b.stomachTicks = stomach;
		return b;
	}

	public boolean has(int flag) {
		return (flags & flag) != 0;
	}

	/** チャレンジ開始・リスポーン時の初期値に戻す。 */
	public void reset() {
		thirst = UsConfig.THIRST_MAX;
		temp = 0f;
		stomachTicks = 0;
		flags = 0;
		timerA = timerB = timerC = 0;
	}
}
