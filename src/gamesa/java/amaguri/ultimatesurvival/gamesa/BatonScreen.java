package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** バトニング：刃の傾きをA/Dでまっすぐに保ち、振り下ろしゲージをスペースで中央帯で止めて叩く。extra=必要ヒット数。 */
public final class BatonScreen extends GameBase {
	private static final int MAX_MISS = 3;
	private static final float START_DELAY = 0.8f;
	private static final float FREEZE = 0.45f;
	private static final float CONTROL = 1.7f; // A/D を押している間の傾きの変化（1/秒）

	private final int need;
	private final float[] ph = newPhases();
	private final float drift = Ui.lerp(0.6f, 1.1f, d);
	private final float tol = Ui.lerp(0.28f, 0.15f, d);
	private final float speed = Ui.lerp(1.0f, 1.9f, d);
	private final float bandW = Ui.lerp(0.22f, 0.10f, d);
	private float t = 0f;
	private float tilt = 0f; // -1〜1
	private float phase = 0f;
	private float freezeLeft = 0f;
	private int lastResult = 0; // 1=命中 2=弱い 3=抜けた
	private int hits = 0;
	private int misses = 0;

	public BatonScreen(OpenMinigamePayload p) {
		super(p);
		this.need = Math.max(1, Math.min(12, p.extra() > 0 ? p.extra() : 3));
	}

	@Override
	protected String help() {
		return "A / D で刃をまっすぐに保ち、スペースで中央の帯で叩く\n傾いたまま叩くと刃が抜ける（3回で失敗）";
	}

	private float pos() {
		float v = phase % 2f;
		return v < 1f ? v : 2f - v;
	}

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		if (t < START_DELAY) return;
		float in = 0f;
		if (isDown(KEY_D) || isDown(KEY_RIGHT)) in += 1f;
		if (isDown(KEY_A) || isDown(KEY_LEFT)) in -= 1f;
		tilt = Ui.clamp(tilt + (drift * wob(t, ph) + in * CONTROL) * dt, -1f, 1f);
		if (freezeLeft > 0f) {
			freezeLeft -= dt;
			return;
		}
		phase += dt * speed;
	}

	@Override
	protected void onKey(int key) {
		if (key == KEY_SPACE) strike();
	}

	@Override
	protected void onClick(int mx, int my, int button) {
		strike();
	}

	private void strike() {
		if (t < START_DELAY || freezeLeft > 0f) return;
		freezeLeft = FREEZE;
		float p = pos();
		int cx = panelX() + panelW() / 2, cy = panelY() + 84;
		boolean straight = Math.abs(tilt) <= tol;
		boolean inBand = Math.abs(p - 0.5f) <= bandW / 2f;
		if (!straight) {
			misses++;
			lastResult = 3;
			tilt = 0f;
			Ui.play(SoundEvents.WOOD_HIT, 0.5f, 0.8f);
			Ui.play(SoundEvents.ANVIL_LAND, 1.6f, 0.25f);
			burst(cx, cy, Ui.STONE_LIGHT, 8);
			shake(3, 240);
			flash(0x44C04030, 200);
			if (misses >= MAX_MISS) {
				toast("刃が抜けて割れない…", Ui.RED, 1000);
				lose();
			}
		} else if (inBand) {
			hits++;
			lastResult = 1;
			burst(cx, cy, Ui.WOOD_LIGHT, 14);
			shake(2, 180);
			flash(0x33FFF2B0, 150);
			if (hits >= need) {
				Ui.play(SoundEvents.WOOD_BREAK, 0.9f, 0.9f);
				win(Ui.clamp(1f - misses / (float) MAX_MISS, 0f, 1f));
			} else {
				Ui.play(SoundEvents.WOOD_BREAK, 1.3f, 0.6f);
			}
		} else {
			lastResult = 2;
			Ui.play(SoundEvents.WOOD_HIT, 1.1f, 0.5f);
			shake(1, 100);
		}
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		// 成功ヒット数・ミス数
		Ui.text(g, font, "割れ " + hits + " / " + need, x + 20, y + 28, Ui.PAPER);
		int mxp = x + w - 20 - MAX_MISS * 16;
		g.text(font, "失敗", mxp - 30, y + 28, Ui.PAPER);
		for (int i = 0; i < MAX_MISS; i++) {
			Ui.box(g, mxp + i * 16, y + 27, 12, 10, i < misses ? Ui.RED : Ui.SOIL_DARK, Ui.INK);
		}
		Ui.bar(g, x + 20, y + 40, w - 40, 5, hits / (float) need, Ui.GREEN);

		// 薪（丸太）とナイフ
		int lx = x + 50, lw = w - 100, ly = y + 84, lh = 26;
		g.fill(lx - 1, ly - 1, lx + lw + 1, ly + lh + 1, Ui.INK);
		g.fill(lx, ly, lx + lw, ly + lh, Ui.WOOD);
		for (int i = 0; i < 3; i++) g.fill(lx, ly + 5 + i * 8, lx + lw, ly + 6 + i * 8, 0xFF74492A);
		int cx = lx + lw / 2;
		int crack = Math.round(hits / (float) need * 10f);
		if (hits > 0) g.fill(cx - crack / 2 - 1, ly, cx + crack / 2 + 1, ly + lh, 0xFF2B1A0C);
		// 刃：根元（丸太の上）を支点に、傾きぶん上端が振れる
		double a = tilt * Math.toRadians(35);
		int tx = cx + (int) Math.round(Math.sin(a) * 52);
		int ty = ly - (int) Math.round(Math.cos(a) * 52);
		Ui.line(g, cx, ly + 6, tx, ty, 5, Ui.INK);
		Ui.line(g, cx, ly + 6, tx, ty, 3, Math.abs(tilt) <= tol ? 0xFFE6ECEF : 0xFFE0A090);
		int hx = tx + (int) Math.round(Math.sin(a) * 16);
		int hy = ty - (int) Math.round(Math.cos(a) * 16);
		Ui.line(g, tx, ty, hx, hy, 6, Ui.INK);
		Ui.line(g, tx, ty, hx, hy, 4, Ui.SOIL_DARK);

		// 傾きメーター（中央の緑が「まっすぐ」）
		int mx0 = x + 50, mw = w - 100, my0 = y + 124;
		float lo = 0.5f - tol / 2f, hi = 0.5f + tol / 2f;
		Ui.hGauge(g, mx0, my0, mw, 8, lo, hi, 0.5f + tilt / 2f, Math.abs(tilt) <= tol ? 0xFF7FD05F : Ui.GREEN);
		g.text(font, "A ←", mx0, my0 + 12, Ui.PAPER);
		String r = "→ D";
		g.text(font, r, mx0 + mw - font.width(r), my0 + 12, Ui.PAPER);
		Ui.centered(g, font, "刃の傾き", x + w / 2, my0 + 12, Ui.PAPER);

		// 振り下ろしゲージ
		float p = pos();
		Ui.hGauge(g, x + 30, y + 154, w - 60, 14, 0.5f - bandW / 2f, 0.5f + bandW / 2f, p, Ui.GREEN);
		String msg;
		int col;
		if (t < START_DELAY) {
			msg = "構え…";
			col = Ui.PAPER;
		} else if (freezeLeft > 0f && lastResult == 1) {
			msg = "ヒット！";
			col = 0xFFB6F08A;
		} else if (freezeLeft > 0f && lastResult == 2) {
			msg = "弱い…（帯の外）";
			col = Ui.YELLOW;
		} else if (freezeLeft > 0f && lastResult == 3) {
			msg = "刃が抜けた！";
			col = Ui.RED;
		} else {
			msg = Math.abs(tilt) <= tol ? "いまだ！ スペース" : "傾きを直せ！";
			col = Math.abs(tilt) <= tol ? Ui.YELLOW : Ui.RED;
		}
		Ui.centered(g, font, msg, x + w / 2, y + 172, col);
	}
}
