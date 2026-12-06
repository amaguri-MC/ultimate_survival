package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 削る：刃の角度の針がふらつく。マウス上下で緑の帯に保つと進む。extra=0 フェザースティック／1 槍。 */
public final class CarveScreen extends GameBase {
	private static final float OUT_LIMIT = 1.0f;
	private static final float OUT_PENALTY = 0.30f;

	private final boolean spear;
	private final float[] ph = newPhases();
	private final float timeLimit = Ui.lerp(55f, 40f, d);
	private final float secondsToFinish = Ui.lerp(9f, 12f, d);
	private final float half = Ui.lerp(0.13f, 0.07f, d);
	private final float amp = Ui.lerp(0.20f, 0.32f, d);
	private final float wobSpeed = Ui.lerp(0.8f, 1.4f, d);
	private float t = 0f;
	private float needle = 0.5f;
	private float progress = 0f;
	private float outT = 0f;
	private float soundT = 0f;
	private int penaltyFlash = 0;

	public CarveScreen(OpenMinigamePayload p) {
		super(p);
		this.spear = p.extra() == 1;
	}

	@Override
	protected String help() {
		return "マウスを上下に動かして、針を緑の帯に保つ\n帯の外に1秒以上いると進みが戻る";
	}

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		float cy = panelY() + panelH() / 2f;
		float n = 0.5f + amp * wob(t * wobSpeed, ph) + (cy - my) / (panelH() * 0.9f);
		needle = Ui.clamp(n, 0f, 1f);
		boolean in = Math.abs(needle - 0.5f) <= half;
		soundT -= dt;
		if (in) {
			outT = 0f;
			progress += dt / secondsToFinish;
			if (soundT <= 0f) {
				soundT = 0.22f;
				Ui.play(SoundEvents.SHEEP_SHEAR, 1.7f + rng.nextFloat() * 0.3f, 0.25f);
				burst(tipX(), tipY(), 0xFFE8D8A0, 2);
			}
		} else {
			outT += dt;
			if (outT >= OUT_LIMIT) {
				outT = 0f;
				progress = Math.max(0f, progress - OUT_PENALTY);
				penaltyFlash = 6;
				Ui.play(SoundEvents.WOOD_BREAK, 0.6f, 0.5f);
				shake(2, 200);
				flash(0x33C04030, 200);
				toast("刃が食い込んだ！ -30%", Ui.RED, 900);
			}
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

	private int tipX() { return panelX() + 24 + 150; }

	private int tipY() { return panelY() + 100; }

	@Override
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		drawTimeBar(g, x, y, w, 1f - t / timeLimit);
		Ui.text(g, font, spear ? "槍の先を尖らせる" : "フェザースティックを作る", x + 16, y + 36, Ui.PAPER);

		int sx = x + 24, sy = y + 100, len = 150, th = 14;
		if (spear) drawSpear(g, sx, sy, len, th);
		else drawFeather(g, sx, sy, len, th);

		// 進捗
		Ui.bar(g, x + 24, y + 142, 150, 10, progress, Ui.YELLOW);
		g.text(font, "進み " + Math.round(progress * 100) + "%", x + 24, y + 156, Ui.PAPER);

		// 角度ゲージ
		int gx = x + w - 70, gy = y + 40, gw = 22, gh = 112;
		Ui.vGauge(g, gx, gy, gw, gh, 0.5f - half, 0.5f + half, needle, penaltyFlash > 0 ? Ui.RED : Ui.GREEN);
		if (penaltyFlash > 0) penaltyFlash--;
		g.text(font, "刃の角度", gx - 10, gy - 11, Ui.PAPER);
		String st = Math.abs(needle - 0.5f) <= half ? "いい角度" : (needle > 0.5f ? "立てすぎ ↓" : "寝かせすぎ ↑");
		int col = Math.abs(needle - 0.5f) <= half ? 0xFFB6F08A : Ui.YELLOW;
		Ui.text(g, font, st, gx - 18, gy + gh + 6, col);
		// 帯の外に長くいる警告
		if (outT > 0f) Ui.bar(g, gx - 24, gy + gh + 20, 70, 4, outT / OUT_LIMIT, Ui.RED);
	}

	private void drawFeather(GuiGraphicsExtractor g, int sx, int sy, int len, int th) {
		g.fill(sx - 1, sy - th / 2 - 1, sx + len + 1, sy + th / 2 + 1, Ui.INK);
		g.fill(sx, sy - th / 2, sx + len, sy + th / 2, Ui.WOOD_LIGHT);
		g.fill(sx, sy - th / 2, sx + len, sy - th / 2 + 2, 0xFFD9A872);
		int n = (int) (progress * 10f);
		for (int k = 0; k < n; k++) {
			int cx = sx + 14 + k * 13;
			// 削りくずのカール
			g.fill(cx, sy - th / 2 - 6, cx + 8, sy - th / 2 - 4, 0xFFF0E2B8);
			g.fill(cx + 6, sy - th / 2 - 10, cx + 8, sy - th / 2 - 4, 0xFFF0E2B8);
			g.fill(cx + 1, sy - th / 2 - 10, cx + 8, sy - th / 2 - 8, 0xFFE0CE98);
			g.fill(cx + 1, sy - th / 2 - 10, cx + 3, sy - th / 2 - 6, 0xFFE0CE98);
		}
		for (int k = 0; k < n; k++) {
			g.fill(sx + 8 + (k * 37) % 130, sy + th / 2 + 4 + (k % 3) * 3, sx + 14 + (k * 37) % 130, sy + th / 2 + 6 + (k % 3) * 3, 0xFFE8D8A0);
		}
	}

	private void drawSpear(GuiGraphicsExtractor g, int sx, int sy, int len, int th) {
		float lt = progress * 90f;
		int xr = sx + len;
		g.fill(sx - 1, sy - th / 2 - 1, xr - 90, sy + th / 2 + 1, Ui.INK);
		for (int s = 0; s <= 90; s += 2) {
			int hh = th / 2;
			if (s < lt) hh = Math.max(1, Math.round(th / 2f * (s / Math.max(1f, lt))));
			int cxp = xr - s - 2;
			g.fill(cxp, sy - hh - 1, cxp + 2, sy + hh + 1, Ui.INK);
		}
		g.fill(sx, sy - th / 2, xr - 90, sy + th / 2, Ui.WOOD_LIGHT);
		for (int s = 0; s <= 90; s += 2) {
			int hh = th / 2;
			if (s < lt) hh = Math.max(1, Math.round(th / 2f * (s / Math.max(1f, lt))));
			int cxp = xr - s - 2;
			g.fill(cxp, sy - hh, cxp + 2, sy + hh, Ui.WOOD_LIGHT);
		}
		// 先端の削りくず
		int n = (int) (progress * 8f);
		for (int k = 0; k < n; k++) {
			g.fill(xr - 80 + k * 9, sy + th / 2 + 4 + (k % 3) * 3, xr - 74 + k * 9, sy + th / 2 + 6 + (k % 3) * 3, 0xFFE8D8A0);
		}
	}
}
