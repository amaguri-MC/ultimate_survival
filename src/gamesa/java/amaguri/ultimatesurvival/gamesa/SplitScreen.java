package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 薪割り：往復するゲージをスペースで中央帯で止める。3回成功で割れ、5回外したら失敗。 */
public final class SplitScreen extends GameBase {
	private static final int NEED = 3;
	private static final int MAX_MISS = 5;
	private static final float START_DELAY = 0.8f;
	private static final float FREEZE = 0.45f;

	private final float speed = Ui.lerp(0.75f, 1.5f, d); // 片道を毎秒どれだけ進むか
	private final float bandW = Ui.lerp(0.20f, 0.09f, d);
	private float t = 0f;
	private float phase = 0f;
	private float freezeLeft = 0f;
	private boolean lastHit = false;
	private int hits = 0;
	private int misses = 0;

	public SplitScreen(OpenMinigamePayload p) {
		super(p);
	}

	@Override
	protected String help() {
		return "スペース（またはクリック）で針を中央の帯で止める\n3回成功で割れる。5回外したら失敗";
	}

	private float pos() {
		float v = phase % 2f;
		return v < 1f ? v : 2f - v;
	}

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		if (t < START_DELAY) return;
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
		int lx = panelX() + panelW() / 2, ly = panelY() + 80;
		if (Math.abs(p - 0.5f) <= bandW / 2f) {
			hits++;
			lastHit = true;
			burst(lx, ly, Ui.WOOD_LIGHT, 14);
			shake(2, 180);
			flash(0x33FFF2B0, 150);
			if (hits >= NEED) {
				Ui.play(SoundEvents.WOOD_BREAK, 0.9f, 0.9f);
				win(Ui.clamp(1f - misses / (float) MAX_MISS, 0f, 1f));
			} else {
				Ui.play(SoundEvents.WOOD_BREAK, 1.2f, 0.6f);
			}
		} else {
			misses++;
			lastHit = false;
			Ui.play(SoundEvents.WOOD_HIT, 0.6f, 0.7f);
			Ui.play(SoundEvents.WOOL_HIT, 0.7f, 0.4f);
			shake(2, 160);
			if (misses >= MAX_MISS) {
				toast("斧が通らない…", Ui.RED, 1000);
				lose();
			}
		}
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		// 丸太。命中が増えるほど割れ目が開く
		int lx = x + 60, lw = w - 120, ly = y + 52, lh = 56;
		g.fill(lx - 1, ly - 1, lx + lw + 1, ly + lh + 1, Ui.INK);
		g.fill(lx, ly, lx + lw, ly + lh, Ui.WOOD);
		for (int i = 0; i < 5; i++) g.fill(lx, ly + 6 + i * 11, lx + lw, ly + 8 + i * 11, 0xFF74492A);
		g.fill(lx, ly, lx + 8, ly + lh, Ui.SOIL_DARK);
		g.fill(lx + lw - 8, ly, lx + lw, ly + lh, Ui.SOIL_DARK);
		int gap = hits * 3;
		int cx = lx + lw / 2;
		if (hits > 0) {
			g.fill(cx - gap, ly, cx + gap, ly + lh, 0xFF2B1A0C);
			for (int i = 0; i < hits * 4; i++) {
				int yy = ly + (i * 13) % lh;
				g.fill(cx - gap - 3 + (i % 3) * 2, yy, cx - gap + 1, yy + 2, 0xFF2B1A0C);
			}
		}
		// 命中・ミスの数
		Ui.text(g, font, "成功", x + 20, y + 36, Ui.PAPER);
		for (int i = 0; i < NEED; i++) pip(g, x + 50 + i * 16, y + 35, i < hits, Ui.GREEN);
		String ms = "ミス " + misses + " / " + MAX_MISS;
		Ui.text(g, font, ms, x + w - 20 - font.width(ms), y + 36, misses >= MAX_MISS - 1 ? Ui.RED : Ui.PAPER);

		// ゲージ
		float p = pos();
		float lo = 0.5f - bandW / 2f, hi = 0.5f + bandW / 2f;
		int gx = x + 30, gw = w - 60, gy = y + 130;
		Ui.hGauge(g, gx, gy, gw, 16, lo, hi, p, Ui.GREEN);
		String msg;
		int col;
		if (t < START_DELAY) {
			msg = "構え…";
			col = Ui.PAPER;
		} else if (freezeLeft > 0f) {
			msg = lastHit ? "命中！" : "外れ…";
			col = lastHit ? 0xFFB6F08A : Ui.RED;
		} else {
			msg = "いまだ！ スペース";
			col = Ui.YELLOW;
		}
		Ui.centered(g, font, msg, x + w / 2, gy + 24, col);
	}

	private void pip(GuiGraphicsExtractor g, int x, int y, boolean on, int color) {
		Ui.box(g, x, y, 12, 10, on ? color : Ui.SOIL_DARK, Ui.INK);
	}
}
