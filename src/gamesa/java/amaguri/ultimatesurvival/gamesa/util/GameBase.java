package amaguri.ultimatesurvival.gamesa.util;

import amaguri.ultimatesurvival.client.MinigameScreen;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * gamesa の画面の共通土台。時間は System.nanoTime の差（dt 秒）で進める（FPS に依存しない）。
 * 成功/失敗は win/lose で予約し、0.6秒結果を見せてから finish する。
 */
public abstract class GameBase extends MinigameScreen {
	protected static final int KEY_ESC = 256;
	protected static final int KEY_SPACE = 32;
	protected static final int KEY_A = 65;
	protected static final int KEY_D = 68;
	protected static final int KEY_S = 83;
	protected static final int KEY_W = 87;
	protected static final int KEY_RIGHT = 262;
	protected static final int KEY_LEFT = 263;
	protected static final int KEY_DOWN = 264;
	protected static final int KEY_UP = 265;

	/** 0〜1に丸めた難しさ。 */
	protected final float d;
	protected final Random rng = new Random();

	private long lastNs = System.nanoTime();
	private boolean ending = false;
	private boolean endOk;
	private float endScore;
	private long endAt;
	private long shakeStart, shakeUntil;
	private int shakeAmp;
	private int sx, sy;
	private int flashColor;
	private long flashStart, flashUntil;
	private final Set<Integer> down = new HashSet<>();
	private static final class Part {
		float x, y, vx, vy, life;
		int color;
	}

	private final List<Part> parts = new ArrayList<>();
	private String toast = "";
	private long toastUntil;
	private int toastColor = Ui.PAPER;

	protected GameBase(OpenMinigamePayload p) {
		super(p);
		this.d = Ui.clamp(p.difficulty(), 0f, 1f);
	}

	// ---- 子クラスが実装 ----
	/** 下に出す操作説明。改行（\n）で2行まで。 */
	protected abstract String help();

	/** 1コマ分の進行（dt は秒）。プレイ中だけ呼ばれる。 */
	protected abstract void update(float dt, int mx, int my);

	/** 盤面の描画。x,y,w,h はパネル（揺れ込み）。 */
	protected abstract void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h);

	protected void onKey(int key) {}

	protected void onKeyUp(int key) {}

	protected void onClick(int mx, int my, int button) {}

	// ---- 部品 ----
	@Override
	protected int panelW() { return 320; }

	@Override
	protected int panelH() { return 210; }

	@Override
	protected int panelX() { return super.panelX() + sx; }

	@Override
	protected int panelY() { return super.panelY() + sy; }

	protected boolean playing() {
		return !ending && !isFinished();
	}

	protected boolean isDown(int key) {
		return down.contains(key);
	}

	protected void shake(int amp, int ms) {
		shakeAmp = amp;
		shakeStart = System.currentTimeMillis();
		shakeUntil = shakeStart + ms;
	}

	protected void flash(int argb, int ms) {
		flashColor = argb;
		flashStart = System.currentTimeMillis();
		flashUntil = flashStart + ms;
	}

	protected void toast(String s, int color, int ms) {
		toast = s;
		toastColor = color;
		toastUntil = System.currentTimeMillis() + ms;
	}

	protected void burst(float x, float y, int color, int n) {
		for (int i = 0; i < n; i++) {
			float a = rng.nextFloat() * 6.2831853f;
			float sp = 30f + rng.nextFloat() * 90f;
			Part p = new Part();
			p.x = x;
			p.y = y;
			p.vx = (float) Math.cos(a) * sp;
			p.vy = (float) Math.sin(a) * sp - 40f;
			p.life = 0.4f + rng.nextFloat() * 0.4f;
			p.color = color;
			parts.add(p);
		}
	}

	/** ふらつき用の滑らかな揺れ（-1〜1）。ph は3つの位相。 */
	protected static float wob(float t, float[] ph) {
		return 0.6f * (float) Math.sin(1.3 * t + ph[0]) + 0.3f * (float) Math.sin(2.9 * t + ph[1]) + 0.1f * (float) Math.sin(5.1 * t + ph[2]);
	}

	protected float[] newPhases() {
		return new float[] {rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f};
	}

	protected void win(float score) {
		if (ending || isFinished()) return;
		ending = true;
		endOk = true;
		endScore = score;
		// サーバーの不正判定（minMillis）に引っかからないよう、開いてから minMillis+300ms 経つまで成功表示を延ばす
		long minWait = type == null ? 0L : (long) type.minMillis + 300L - elapsedMillis();
		endAt = System.currentTimeMillis() + Math.max(600L, minWait);
		flash(0x8860C060, 500);
		Ui.play(SoundEvents.PLAYER_LEVELUP, 1.3f, 0.5f);
	}

	protected void lose() {
		if (ending || isFinished()) return;
		ending = true;
		endOk = false;
		endScore = 0f;
		endAt = System.currentTimeMillis() + 600;
		flash(0x88C04030, 500);
		shake(4, 400);
		Ui.play(SoundEvents.VILLAGER_NO, 1.0f, 0.6f);
	}

	// ---- 入力 ----
	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == KEY_ESC) return super.keyPressed(e);
		boolean first = down.add(k);
		if (first && playing()) onKey(k);
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		int k = e.key();
		down.remove(k);
		if (playing()) onKeyUp(k);
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (playing()) onClick((int) e.x(), (int) e.y(), e.button());
		return true;
	}

	@Override
	public void onClose() {
		// 結果表示中に ESC を押したら、決まった結果のまま閉じる
		if (ending && !isFinished()) {
			// 成功表示中は最短時間を待つ必要があるので閉じない（早く送ると不正扱いで失敗になる）
			if (endOk && System.currentTimeMillis() < endAt) return;
			finish(endOk, endScore);
		} else super.onClose();
	}

	@Override
	public void tick() {
		checkEnd();
	}

	private void checkEnd() {
		if (ending && !isFinished() && System.currentTimeMillis() >= endAt) finish(endOk, endScore);
	}

	// ---- 描画 ----
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		long nowNs = System.nanoTime();
		float dt = Math.min(0.1f, (nowNs - lastNs) / 1.0e9f);
		lastNs = nowNs;
		long now = System.currentTimeMillis();

		if (now < shakeUntil) {
			float k = (float) (shakeUntil - now) / Math.max(1, shakeUntil - shakeStart);
			int a = Math.max(1, Math.round(shakeAmp * k));
			sx = rng.nextInt(a * 2 + 1) - a;
			sy = rng.nextInt(a * 2 + 1) - a;
		} else {
			sx = 0;
			sy = 0;
		}

		if (playing()) update(dt, mx, my);
		stepParts(dt);

		drawFrame(g, null);
		int x = panelX(), y = panelY(), w = panelW(), h = panelH();
		draw(g, mx, my, x, y, w, h);
		drawHelp(g, x, y, w, h);
		drawParts(g);


		if (now < flashUntil) {
			float k = (float) (flashUntil - now) / Math.max(1, flashUntil - flashStart);
			int a = Math.round(((flashColor >>> 24) & 0xFF) * k);
			g.fill(x, y, x + w, y + h, Ui.alpha(flashColor, a));
		}

		if (ending) {
			int by = y + h / 2 - 16;
			g.fill(x, by, x + w, by + 32, endOk ? 0xE02F6B2A : 0xE07A2418);
			g.fill(x, by, x + w, by + 2, Ui.INK);
			g.fill(x, by + 30, x + w, by + 32, Ui.INK);
			Ui.centered(g, font, endOk ? "成功！" : "失敗…", x + w / 2, by + 12, endOk ? 0xFFFFF2A0 : 0xFFFFC8B8);
		}
		checkEnd();
	}

	private void drawHelp(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (System.currentTimeMillis() < toastUntil) {
			// 一時メッセージは操作説明の位置に重ねて出す
			g.fill(x + 4, y + h - 28, x + w - 4, y + h - 3, 0xFF2B2116);
			Ui.centered(g, font, toast, x + w / 2, y + h - 20, toastColor);
			return;
		}
		String[] lines = help().split("\n");
		int ly = y + h - 11 * lines.length - 3;
		for (String s : lines) {
			g.centeredText(font, s, x + w / 2, ly, Ui.PAPER);
			ly += 11;
		}
	}

	private void stepParts(float dt) {
		for (int i = parts.size() - 1; i >= 0; i--) {
			Part p = parts.get(i);
			p.life -= dt;
			if (p.life <= 0f) {
				parts.remove(i);
				continue;
			}
			p.vy += 260f * dt;
			p.x += p.vx * dt;
			p.y += p.vy * dt;
		}
	}

	private void drawParts(GuiGraphicsExtractor g) {
		for (Part p : parts) {
			int x = Math.round(p.x), y = Math.round(p.y);
			g.fill(x, y, x + 2, y + 2, p.color);
		}
	}

	/** 上の制限時間バー（残り割合 frac）。 */
	protected void drawTimeBar(GuiGraphicsExtractor g, int x, int y, int w, float frac) {
		int c = frac > 0.3f ? Ui.YELLOW : Ui.RED;
		Ui.bar(g, x + 12, y + 23, w - 24, 5, frac, c);
	}
}
