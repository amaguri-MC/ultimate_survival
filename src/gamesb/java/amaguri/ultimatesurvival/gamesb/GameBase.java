package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.client.MinigameScreen;
import amaguri.ultimatesurvival.gamesb.util.Ui;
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
 * gamesb 共通の土台。時間は System 時刻の差（dt）で進める（FPS に依存しない）。
 * 終わり方：end(ok, score) で「成功！／失敗…」を0.6秒見せてから finish。ESC は失敗（バナー中は結果をすぐ確定）。
 */
public abstract class GameBase extends MinigameScreen {
	private long lastNs = System.nanoTime();
	private Boolean endOk;
	private float endScore;
	private long endAtMs;
	private long flashUntil, flashLen = 1;
	private int flashRgb;
	private long shakeUntil, shakeLen = 1;
	private float shakeAmp;
	private final Set<Integer> held = new HashSet<>();
	private final List<Fx> fx = new ArrayList<>();
	protected final Random rng = new Random();
	protected double mouseX, mouseY;

	/** 粒（火花・煙など）。 */
	private static final class Fx {
		float x, y, vx, vy, ay, life, max, size;
		int rgb;
	}

	protected GameBase(OpenMinigamePayload p) {
		super(p);
	}

	// ---- サブクラスが実装する ----
	/** 上に出す「何を作るか」の説明。 */
	protected abstract String goal();
	/** 下に出す操作説明（最大2行）。 */
	protected abstract String[] help();
	/** 毎フレーム（と tick）に呼ばれる。終了後は呼ばれない。dt は秒。 */
	protected abstract void update(float dt);
	protected abstract void drawGame(GuiGraphicsExtractor g, int mx, int my);

	protected void onKey(int key, boolean down) {}
	protected void onMouseDown(double x, double y, int button) {}
	protected void onMouseDrag(double x, double y) {}
	protected void onMouseUp(double x, double y, int button) {}

	// ---- 共通の計算・演出 ----
	protected final float difficultyClamped() {
		return Ui.clamp(difficulty, 0f, 1f);
	}

	protected final float now() {
		return elapsedMillis() / 1000f;
	}

	protected final boolean ended() {
		return endOk != null;
	}

	protected final boolean isHeld(int key) {
		return held.contains(key);
	}

	protected int gx() { return panelX() + 10; }
	protected int gw() { return panelW() - 20; }
	protected int top() { return panelY() + 34; }
	protected int bottom() { return panelY() + panelH() - 28; }

	@Override protected int panelW() { return 340; }
	@Override protected int panelH() { return 210; }

	protected void flash(int rgb, long ms) {
		flashRgb = rgb;
		flashLen = Math.max(1, ms);
		flashUntil = elapsedMillis() + ms;
	}

	protected void shake(float amp, long ms) {
		shakeAmp = amp;
		shakeLen = Math.max(1, ms);
		shakeUntil = elapsedMillis() + ms;
	}

	protected void particle(float x, float y, float vx, float vy, float ay, float life, int rgb, float size) {
		if (fx.size() > 400) return;
		Fx f = new Fx();
		f.x = x; f.y = y; f.vx = vx; f.vy = vy; f.ay = ay;
		f.life = life; f.max = life; f.rgb = rgb; f.size = size;
		fx.add(f);
	}

	protected final void end(boolean ok, float score) {
		end(ok, score, 600);
	}

	protected final void end(boolean ok, float score, long showMs) {
		if (endOk != null || isFinished()) return;
		endOk = ok;
		endScore = score;
		endAtMs = elapsedMillis() + showMs;
		if (ok) {
			flash(0xFFE08A, 500);
			Ui.play(SoundEvents.PLAYER_LEVELUP, 1.2f, 0.5f);
		} else {
			flash(0xD03020, 500);
			shake(3f, 400);
			Ui.play(SoundEvents.VILLAGER_NO, 0.9f, 0.7f);
		}
	}

	private void step() {
		long n = System.nanoTime();
		float dt = Math.min(0.1f, (n - lastNs) / 1.0e9f);
		lastNs = n;
		if (isFinished()) return;
		for (int i = fx.size() - 1; i >= 0; i--) {
			Fx f = fx.get(i);
			f.life -= dt;
			if (f.life <= 0) { fx.remove(i); continue; }
			f.vy += f.ay * dt;
			f.x += f.vx * dt;
			f.y += f.vy * dt;
		}
		if (endOk != null) {
			if (elapsedMillis() >= endAtMs) finish(endOk, endScore);
			return;
		}
		if (dt > 0f) update(dt);
	}

	@Override
	public void tick() {
		super.tick();
		step();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		mouseX = mx;
		mouseY = my;
		step();
		drawFrame(g, null);
		int x = panelX(), y = panelY(), w = panelW(), h = panelH();
		Ui.ctext(g, font, goal(), x + w / 2, y + 22, Ui.PAPER);
		long now = elapsedMillis();
		g.pose().pushMatrix();
		if (now < shakeUntil) {
			float k = shakeAmp * (shakeUntil - now) / shakeLen;
			g.pose().translate((rng.nextFloat() - 0.5f) * 2f * k, (rng.nextFloat() - 0.5f) * 2f * k);
		}
		drawGame(g, mx, my);
		for (Fx f : fx) {
			int a = (int) (255f * Math.min(1f, f.life / f.max));
			int s = Math.max(1, Math.round(f.size));
			int ix = Math.round(f.x), iy = Math.round(f.y);
			g.fill(ix, iy, ix + s, iy + s, Ui.argb(a, f.rgb));
		}
		g.pose().popMatrix();
		if (now < flashUntil) {
			int a = (int) (110f * (flashUntil - now) / flashLen);
			g.fill(x, y, x + w, y + h, Ui.argb(a, flashRgb));
		}
		String[] hl = help();
		for (int i = 0; i < hl.length && i < 2; i++) {
			g.centeredText(font, hl[i], x + w / 2, y + h - 23 + i * 11, 0xFFD8CFC0);
		}
		if (endOk != null) {
			int cy = y + h / 2;
			g.fill(x, cy - 24, x + w, cy + 24, 0xDD1A1208);
			Ui.bigText(g, font, endOk ? "成功！" : "失敗…", x + w / 2, cy, 3f, endOk ? 0xFF8BE04E : 0xFFFF6A52);
		}
	}

	// ---- 入力 ----
	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (e.isEscape()) {
			if (endOk != null) finish(endOk, endScore);
			else onClose();
			return true;
		}
		if (isFinished()) return true;
		if (held.add(k) && endOk == null) onKey(k, true);
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		int k = e.key();
		held.remove(k);
		if (!isFinished() && endOk == null) onKey(k, false);
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		mouseX = e.x();
		mouseY = e.y();
		if (!isFinished() && endOk == null) onMouseDown(e.x(), e.y(), e.button());
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		mouseX = e.x();
		mouseY = e.y();
		if (!isFinished() && endOk == null) onMouseDrag(e.x(), e.y());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		mouseX = e.x();
		mouseY = e.y();
		if (!isFinished() && endOk == null) onMouseUp(e.x(), e.y(), e.button());
		return true;
	}

	@Override
	public void mouseMoved(double x, double y) {
		mouseX = x;
		mouseY = y;
	}

	protected static boolean inside(double x, double y, int x0, int y0, int x1, int y1) {
		return x >= x0 && x < x1 && y >= y0 && y < y1;
	}
}
