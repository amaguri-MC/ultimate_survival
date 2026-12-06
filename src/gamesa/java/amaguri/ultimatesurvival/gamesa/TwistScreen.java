package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 撚る：A/D を交互に。張りゲージを帯に保つと進む。強すぎると切れ、弱いとほどける。 */
public final class TwistScreen extends GameBase {
	/** 張り1.0に相当する毎秒の入力回数。 */
	private static final float RATE_FULL = 6.5f;
	private static final float SNAP_LEVEL = 0.92f;
	private static final float SNAP_SECONDS = 0.5f;
	private static final float UNRAVEL_PER_SEC = 0.05f;

	private final float timeLimit = Ui.lerp(40f, 28f, d);
	private final float secondsToFinish = Ui.lerp(9f, 11f, d);
	private final float half = Ui.lerp(0.17f, 0.09f, d);
	private float t = 0f;
	private float lastPress = -10f;
	private int lastKey = 0; // 1=A 2=D
	private float rate = 0f;
	private float tension = 0f;
	private float progress = 0f;
	private float snapT = 0f;
	private int pressCount = 0;

	public TwistScreen(OpenMinigamePayload p) {
		super(p);
	}

	@Override
	protected String help() {
		return "A と D を交互にリズムよく押す\n張りが緑の帯の間は進む。速すぎると切れ、遅いとほどける";
	}

	@Override
	protected void onKey(int key) {
		int k = (key == KEY_A || key == KEY_LEFT) ? 1 : ((key == KEY_D || key == KEY_RIGHT) ? 2 : 0);
		if (k == 0) return;
		if (k == lastKey) {
			// 同じ側を続けて押した：乱れる
			rate *= 0.7f;
			Ui.play(SoundEvents.WOOL_HIT, 0.6f, 0.3f);
			return;
		}
		float interval = Math.max(0.05f, t - lastPress);
		float inst = lastKey == 0 ? 3f : Math.min(12f, 1f / interval);
		rate = lastKey == 0 ? inst : rate * 0.5f + inst * 0.5f;
		lastKey = k;
		lastPress = t;
		pressCount++;
		Ui.play(SoundEvents.WOOL_HIT, 0.8f + tension * 0.6f, 0.35f);
	}

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		float target = Math.min(1.3f, rate / RATE_FULL);
		float since = t - lastPress;
		if (since > 0.3f) target = Math.min(target, (1f / since) / RATE_FULL);
		if (lastKey == 0) target = 0f;
		tension += (target - tension) * Math.min(1f, 8f * dt);

		float lo = 0.5f - half, hi = 0.5f + half;
		if (tension >= lo && tension <= hi) {
			progress += dt / secondsToFinish;
		} else if (tension < lo && lastKey != 0) {
			progress = Math.max(0f, progress - UNRAVEL_PER_SEC * dt);
		}
		if (tension > SNAP_LEVEL) {
			snapT += dt;
			if (snapT > 0.2f) shake(1, 100);
		} else {
			snapT = Math.max(0f, snapT - dt * 2f);
		}
		if (snapT >= SNAP_SECONDS) {
			Ui.play(SoundEvents.SHEEP_SHEAR, 0.8f, 0.8f);
			toast("紐が切れた！", Ui.RED, 1200);
			lose();
			return;
		}
		if (progress >= 1f) {
			progress = 1f;
			win(Ui.clamp(1f - t / timeLimit, 0f, 1f));
			return;
		}
		if (t >= timeLimit) {
			toast("時間切れ…", Ui.RED, 800);
			lose();
		}
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		drawTimeBar(g, x, y, w, 1f - t / timeLimit);
		float lo = 0.5f - half, hi = 0.5f + half;
		int gx = x + 30, gw = w - 60;
		Ui.centered(g, font, "張り", x + w / 2, y + 34, Ui.PAPER);
		int bandColor = (tension >= lo && tension <= hi) ? 0xFF7FD05F : Ui.GREEN;
		Ui.hGauge(g, gx, y + 46, gw, 14, lo, hi, Math.min(1f, tension), bandColor);
		g.text(font, "ほどける", gx, y + 64, Ui.PAPER);
		g.text(font, "切れる", gx + gw - font.width("切れる"), y + 64, Ui.PAPER);
		// 切れそうな警告（右端を赤く）
		if (tension > 0.8f) g.fill(gx + gw - 4, y + 46, gx + gw, y + 60, Ui.RED);

		// 紐：進捗ぶん右へ伸びる。斜めの縞で撚りを表す
		int ry = y + 96, rx = gx, rw = gw;
		g.fill(rx - 2, ry - 8, rx + rw + 2, ry + 10, Ui.INK);
		g.fill(rx - 1, ry - 7, rx + rw + 1, ry + 9, Ui.SOIL_DARK);
		int len = Math.round(rw * progress);
		float twist = pressCount * 2f;
		for (int i = 0; i < len; i += 4) {
			int c = (((i / 4) + (int) twist) % 2 == 0) ? 0xFFC8B070 : 0xFF8A7440;
			g.fill(rx + i, ry - 6, Math.min(rx + len, rx + i + 4), ry + 8, c);
			g.fill(rx + i + 1, ry - 6 + ((i / 4) % 3) * 3, Math.min(rx + len, rx + i + 3), ry - 4 + ((i / 4) % 3) * 3, 0xFFE8D8A0);
		}
		g.text(font, "進み " + Math.round(progress * 100) + "%", rx, ry + 16, Ui.PAPER);

		// キー表示：次に押すほうを光らせる
		int ky = y + 134;
		keyBox(g, x + w / 2 - 50, ky, "A", lastKey != 1);
		keyBox(g, x + w / 2 + 14, ky, "D", lastKey != 2);
		String st = tension < lo ? (lastKey == 0 ? "A か D を押して始めよう" : "弱い…") : (tension > hi ? "強すぎ！" : "ちょうどいい！");
		int col = (tension >= lo && tension <= hi) ? 0xFFB6F08A : (tension > hi ? Ui.RED : Ui.YELLOW);
		Ui.centered(g, font, st, x + w / 2, ky + 30, col);
	}

	private void keyBox(GuiGraphicsExtractor g, int x, int y, String s, boolean next) {
		Ui.box(g, x, y, 36, 24, next ? Ui.YELLOW : Ui.SOIL, Ui.INK);
		g.centeredText(font, s, x + 18, y + 8, next ? Ui.INK : Ui.PAPER);
	}
}
