package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** こねる：マウスでろくろの上を円を描くように動かす。回す速さを一定の帯に保つと土器の壁が上がる。 */
public final class KneadScreen extends GameBase {
	private static final float CENTER_SPEED = 5.5f;
	private static final float MAX_SPEED = 12f;
	private static final float BUILD_SECONDS = 14f;
	private static final float TEAR_LOSS = 0.05f;
	private static final float MIN_R = 12f;
	private static final float MAX_R = 66f;
	private static final float SAMPLE = 0.05f;

	private final float lo, hi, timeLimit;
	private double lastAngle;
	private boolean haveAngle;
	private float angAcc, tAcc;
	private float omega;
	private float height;
	private float wheel;
	private float soundCd;
	private int milestone;
	private float tearT;

	public KneadScreen(OpenMinigamePayload p) {
		super(p);
		float d = difficultyClamped();
		float half = Ui.lerp(2.2f, 1.1f, d);
		this.lo = CENTER_SPEED - half;
		this.hi = CENTER_SPEED + half;
		this.timeLimit = Ui.lerp(46f, 32f, d);
	}

	private int wheelX() { return panelX() + 92; }
	private int wheelY() { return top() + 56; }

	@Override protected String goal() { return "粘土をこねて、土器の壁を立ち上げる"; }

	@Override protected String[] help() {
		return new String[] { "マウスをろくろの上で円を描くように動かす", "速さを緑の帯に保つ。遅いと進まず、速すぎると壁が裂ける" };
	}

	@Override
	protected void update(float dt) {
		double dx = mouseX - wheelX(), dy = mouseY - wheelY();
		double r = Math.sqrt(dx * dx + dy * dy);
		tAcc += dt;
		if (r >= MIN_R && r <= MAX_R) {
			double a = Math.atan2(dy, dx);
			if (haveAngle) {
				double da = a - lastAngle;
				while (da > Math.PI) da -= Math.PI * 2;
				while (da < -Math.PI) da += Math.PI * 2;
				angAcc += (float) da;
			}
			lastAngle = a;
			haveAngle = true;
		} else {
			haveAngle = false;
		}
		if (tAcc >= SAMPLE) {
			float w = Math.abs(angAcc) / tAcc;
			omega = omega * 0.6f + Math.min(w, MAX_SPEED + 4f) * 0.4f;
			wheel += angAcc;
			angAcc = 0f;
			tAcc = 0f;
		}
		if (!haveAngle && omega > 0f) omega *= Math.max(0f, 1f - dt * 6f);
		if (omega < 0.1f) omega = 0f;
		boolean good = omega >= lo && omega <= hi;
		if (good) {
			height += dt / BUILD_SECONDS;
			soundCd -= dt;
			if (soundCd <= 0f) {
				soundCd = 0.35f;
				Ui.play(SoundEvents.MUD_HIT, 0.9f + rng.nextFloat() * 0.2f, 0.45f);
			}
		} else if (omega > hi + 1.5f) {
			height -= TEAR_LOSS * dt;
			tearT -= dt;
			if (tearT <= 0f) {
				tearT = 0.5f;
				Ui.play(SoundEvents.MUD_BREAK, 1.0f, 0.4f);
				shake(1.5f, 150);
				int px = panelX() + 250, py = top() + 110 - Math.round(height * 80f);
				for (int i = 0; i < 4; i++) particle(px + (rng.nextFloat() - 0.5f) * 30f, py, (rng.nextFloat() - 0.5f) * 50f, -30f, 150f, 0.5f, 0x9A5A38, 2f);
			}
		}
		height = Ui.clamp(height, 0f, 1f);
		int ms = (int) (height * 5f);
		if (ms > milestone) {
			milestone = ms;
			if (ms < 5) {
				Ui.play(SoundEvents.MUD_PLACE, 1.1f, 0.6f);
				flash(0xC07848, 180);
			}
		}
		if (height >= 1f) {
			end(true, 1f);
			return;
		}
		if (now() >= timeLimit) end(false, 0f);
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		int x = gx(), t = top();
		Ui.board(g, x, t, x + gw(), bottom());
		// ろくろ（見下ろし）
		int wx = wheelX(), wy = wheelY();
		Ui.disc(g, wx, wy, 44, 0xFF3B2512);
		Ui.disc(g, wx, wy, 42, 0xFF8A6A40);
		Ui.ring(g, wx, wy, 36, 36, 0xFF3B2512);
		Ui.disc(g, wx, wy, 20, 0xFFB86A44);
		for (int i = 0; i < 6; i++) {
			double a = wheel + i * Math.PI / 3;
			g.fill(wx + (int) (Math.cos(a) * 14) - 1, wy + (int) (Math.sin(a) * 14) - 1, wx + (int) (Math.cos(a) * 14) + 2, wy + (int) (Math.sin(a) * 14) + 2, 0xFF8A4A2C);
		}
		// 手の位置
		g.fill((int) mouseX - 2, (int) mouseY - 2, (int) mouseX + 3, (int) mouseY + 3, 0xFFFFE8B0);
		// 速さのゲージ
		Ui.text(g, font, "回す速さ", x + 6, t + 104, Ui.PAPER);
		Ui.band(g, x + 6, t + 116, 170, 10, lo / MAX_SPEED, hi / MAX_SPEED, omega / MAX_SPEED);
		// 土器（横から見た図）。高さに応じて壁の段が増える
		int px = panelX() + 250, base = t + 112;
		g.fill(px - 40, base, px + 40, base + 6, 0xFF3B2512);
		g.fill(px - 38, base + 1, px + 38, base + 5, 0xFF6A4A2A);
		int rows = Math.round(height * 80f);
		for (int r = 0; r < rows; r += 2) {
			float k = r / 80f;
			int hw = Math.round(22f + 14f * (float) Math.sin(k * Math.PI * 0.9f));
			boolean a = ((r / 2) & 1) == 0;
			g.fill(px - hw, base - r - 2, px + hw, base - r, a ? 0xFFB86A44 : 0xFFA85C3A);
			g.fill(px - hw + 4, base - r - 2, px + hw - 4, base - r, a ? 0xFFC88054 : 0xFFB87048);
		}
		if (rows > 0) {
			int k = Math.round(22f + 14f * (float) Math.sin(rows / 80f * Math.PI * 0.9f));
			g.fill(px - k + 5, base - rows, px + k - 5, base - rows + 1, 0xFF4A2A18);
		}
		Ui.ctext(g, font, "壁の高さ " + Math.round(height * 100) + "%", px, t + 124, Ui.PAPER);
		int left = Math.max(0, (int) Math.ceil(timeLimit - now()));
		Ui.text(g, font, "残り" + left + "秒", panelX() + panelW() - 66, t + 3, left <= 5 ? 0xFFFF8060 : Ui.PAPER);
	}
}
