package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 研ぐ：マウス左右で刃を往復させつつ、上下で角度の針を緑帯（15〜20°）に保つ。 */
public final class SharpenScreen extends GameBase {
	private static final float SCALE_DEG = 40f; // ゲージ全体＝0〜40°
	private static final float BAND_LO_DEG = 15f;
	private static final float BAND_HI_DEG = 20f;
	/** 1秒に数えるマウス移動の上限（px）。短時間でのクリア防止。 */
	private static final float MAX_SPEED = 500f;

	private final float[] ph = newPhases();
	private final float timeLimit = Ui.lerp(50f, 36f, d);
	private final float totalTravel = Ui.lerp(1500f, 2200f, d);
	private final float widen = Ui.lerp(1.5f, 0.85f, d); // 帯の広げ具合（やさしいほど広い）
	private final float amp = Ui.lerp(0.08f, 0.15f, d);
	private final float wobSpeed = Ui.lerp(0.8f, 1.3f, d);
	private float t = 0f;
	private float angle = 0.4375f; // 0〜1
	private float progress = 0f;
	private float prevBx = Float.NaN;
	private float travelSound = 0f;
	private float scratchT = 0f;
	private float bladeX;

	public SharpenScreen(OpenMinigamePayload p) {
		super(p);
	}

	@Override
	protected String help() {
		return "マウスを左右に動かして刃を往復、上下で角度を調整\n針が緑の帯（15〜20°）のときだけ研げる";
	}

	private float bandLo() {
		float c = (BAND_LO_DEG + BAND_HI_DEG) / 2f / SCALE_DEG;
		return c - (BAND_HI_DEG - BAND_LO_DEG) / 2f / SCALE_DEG * widen;
	}

	private float bandHi() {
		float c = (BAND_LO_DEG + BAND_HI_DEG) / 2f / SCALE_DEG;
		return c + (BAND_HI_DEG - BAND_LO_DEG) / 2f / SCALE_DEG * widen;
	}

	private int stoneL() { return panelX() + 24; }

	private int stoneR() { return panelX() + panelW() - 96; }

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		float cy = panelY() + panelH() / 2f;
		float c = (BAND_LO_DEG + BAND_HI_DEG) / 2f / SCALE_DEG;
		angle = Ui.clamp(c + amp * wob(t * wobSpeed, ph) + (cy - my) / (panelH() * 1.5f), 0f, 1f);
		boolean in = angle >= bandLo() && angle <= bandHi();

		float bx = Ui.clamp(mx, stoneL() + 6, stoneR() - 6);
		bladeX = bx;
		if (!Float.isNaN(prevBx)) {
			float moved = Math.min(Math.abs(bx - prevBx), MAX_SPEED * dt);
			if (in && moved > 0f) {
				progress += moved / totalTravel;
				travelSound += moved;
				if (travelSound > 34f) {
					travelSound = 0f;
					Ui.play(SoundEvents.GRINDSTONE_USE, 1.4f + rng.nextFloat() * 0.3f, 0.12f);
					burst(bx, panelY() + 116, 0xFFFFE0A0, 2);
				}
			} else if (!in && moved > 0f) {
				scratchT += moved;
				if (scratchT > 60f) {
					scratchT = 0f;
					Ui.play(SoundEvents.STONE_HIT, 0.5f, 0.25f);
				}
			}
		}
		prevBx = bx;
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
		boolean in = angle >= bandLo() && angle <= bandHi();

		// 砥石
		int l = stoneL(), r = stoneR(), top = y + 112, th = 26;
		g.fill(l - 1, top - 1, r + 1, top + th + 1, Ui.INK);
		g.fill(l, top, r, top + th, Ui.STONE);
		g.fill(l, top, r, top + 4, Ui.STONE_LIGHT);
		g.fill(l, top + th - 4, r, top + th, Ui.STONE_DARK);
		for (int i = 0; i < 6; i++) g.fill(l + 10 + i * 31, top + 8 + (i % 2) * 6, l + 24 + i * 31, top + 10 + (i % 2) * 6, Ui.STONE_DARK);

		// 刃：角度に合わせて傾ける（0〜40°）
		float deg = angle * SCALE_DEG;
		double rad = Math.toRadians(deg);
		int bx = Math.round(Float.isNaN(prevBx) ? (l + r) / 2f : bladeX);
		int len = 64;
		int ex = bx + (int) Math.round(Math.cos(rad) * len);
		int ey = top - 1 - (int) Math.round(Math.sin(rad) * len);
		Ui.line(g, bx, top - 1, ex, ey, 5, Ui.INK);
		Ui.line(g, bx, top - 1, ex, ey, 3, in ? 0xFFE6ECEF : 0xFFB0B8BC);
		Ui.line(g, ex, ey, ex + 16, ey - 2 - (int) (rad * 4), 6, Ui.INK);
		Ui.line(g, ex, ey, ex + 16, ey - 2 - (int) (rad * 4), 4, Ui.WOOD);

		// 進捗
		Ui.bar(g, l, y + 150, r - l, 10, progress, Ui.YELLOW);
		g.text(font, "切れ味 " + Math.round(progress * 100) + "%", l, y + 164, Ui.PAPER);

		// 角度ゲージ
		int gx = x + w - 70, gy = y + 40, gw = 22, gh = 112;
		Ui.vGauge(g, gx, gy, gw, gh, bandLo(), bandHi(), angle, in ? 0xFF7FD05F : Ui.GREEN);
		g.text(font, "角度", gx + 2, gy - 11, Ui.PAPER);
		g.text(font, "15-20°", gx + gw + 6, gy + gh / 2 - 4, Ui.PAPER);
		Ui.text(g, font, Math.round(deg) + "°", gx + 2, gy + gh + 6, in ? 0xFFB6F08A : Ui.YELLOW);
	}
}
