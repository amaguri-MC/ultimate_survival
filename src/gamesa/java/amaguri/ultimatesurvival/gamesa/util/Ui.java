package amaguri.ultimatesurvival.gamesa.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/** gamesa 共通の描画・音の部品（fill と text だけで描く）。 */
public final class Ui {
	private Ui() {}

	// 木と石の手作業らしい色
	public static final int INK = 0xFF1A1208;
	public static final int SOIL_LIGHT = 0xFFC9A26A;
	public static final int SOIL = 0xFF9C7440;
	public static final int SOIL_DARK = 0xFF5A3C1E;
	public static final int WOOD = 0xFF8B5E34;
	public static final int WOOD_LIGHT = 0xFFB98350;
	public static final int STONE = 0xFF8A8883;
	public static final int STONE_LIGHT = 0xFFA9A7A1;
	public static final int STONE_DARK = 0xFF4A4844;
	public static final int GREEN = 0xFF5FA84A;
	public static final int RED = 0xFFC4452F;
	public static final int YELLOW = 0xFFE8A33A;
	public static final int PAPER = 0xFFD8CFC0;

	public static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	public static int alpha(int argb, int a) {
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	public static void play(SoundEvent ev, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, volume));
	}

	/** 縁付きの箱（fill が内側、border が外側1px）。 */
	public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
		g.fill(x, y, x + w, y + h, fill);
	}

	/** 縁取り文字（左上基準）。 */
	public static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int color) {
		g.text(f, s, x - 1, y, INK);
		g.text(f, s, x + 1, y, INK);
		g.text(f, s, x, y - 1, INK);
		g.text(f, s, x, y + 1, INK);
		g.text(f, s, x, y, color);
	}

	/** 縁取り文字（中央揃え）。 */
	public static void centered(GuiGraphicsExtractor g, Font f, String s, int cx, int y, int color) {
		text(g, f, s, cx - f.width(s) / 2, y, color);
	}

	/** 横ゲージ。lo..hi（0〜1）が帯。value（0〜1）が針。 */
	public static void hGauge(GuiGraphicsExtractor g, int x, int y, int w, int h, float lo, float hi, float value, int bandColor) {
		box(g, x, y, w, h, SOIL_DARK, INK);
		int b0 = x + Math.round(w * clamp(lo, 0, 1));
		int b1 = x + Math.round(w * clamp(hi, 0, 1));
		g.fill(b0, y, Math.max(b0 + 1, b1), y + h, bandColor);
		int nx = x + Math.round(w * clamp(value, 0, 1));
		g.fill(nx - 2, y - 3, nx + 2, y + h + 3, INK);
		g.fill(nx - 1, y - 2, nx + 1, y + h + 2, 0xFFFFF2D0);
	}

	/** 縦ゲージ（0が下、1が上）。 */
	public static void vGauge(GuiGraphicsExtractor g, int x, int y, int w, int h, float lo, float hi, float value, int bandColor) {
		box(g, x, y, w, h, SOIL_DARK, INK);
		int yb0 = y + h - Math.round(h * clamp(lo, 0, 1));
		int yb1 = y + h - Math.round(h * clamp(hi, 0, 1));
		g.fill(x, yb1, x + w, Math.max(yb1 + 1, yb0), bandColor);
		int ny = y + h - Math.round(h * clamp(value, 0, 1));
		g.fill(x - 3, ny - 2, x + w + 3, ny + 2, INK);
		g.fill(x - 2, ny - 1, x + w + 2, ny + 1, 0xFFFFF2D0);
	}

	/** 進捗バー（frac 0〜1）。 */
	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int color) {
		box(g, x, y, w, h, SOIL_DARK, INK);
		int fw = Math.round(w * clamp(frac, 0, 1));
		if (fw > 0) g.fill(x, y, x + fw, y + h, color);
	}

	/** 太さ t の線（小さな四角を並べる）。 */
	public static void line(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int t, int color) {
		int dx = x1 - x0, dy = y1 - y0;
		int n = Math.max(Math.abs(dx), Math.abs(dy));
		if (n == 0) {
			g.fill(x0, y0, x0 + t, y0 + t, color);
			return;
		}
		int half = t / 2;
		for (int i = 0; i <= n; i++) {
			int px = x0 + Math.round((float) dx * i / n);
			int py = y0 + Math.round((float) dy * i / n);
			g.fill(px - half, py - half, px - half + t, py - half + t, color);
		}
	}

	/** 矢印。dir: 0=上 1=下 2=左 3=右。s は先端までの長さ。 */
	public static void arrow(GuiGraphicsExtractor g, int cx, int cy, int s, int dir, int color) {
		// 上向きのローカル座標（u=横, v=下が正）で作って回す
		for (int i = 0; i < s; i++) {
			rect(g, cx, cy, dir, -i - 1, -s + i, i + 1, -s + i + 1, color);
		}
		int sh = Math.max(1, s / 3);
		rect(g, cx, cy, dir, -sh, 0, sh, s, color);
	}

	private static void rect(GuiGraphicsExtractor g, int cx, int cy, int dir, int u0, int v0, int u1, int v1, int c) {
		int x0, y0, x1, y1;
		switch (dir) {
			case 1 -> { x0 = u0; x1 = u1; y0 = -v1; y1 = -v0; }
			case 2 -> { x0 = v0; x1 = v1; y0 = u0; y1 = u1; }
			case 3 -> { x0 = -v1; x1 = -v0; y0 = u0; y1 = u1; }
			default -> { x0 = u0; x1 = u1; y0 = v0; y1 = v1; }
		}
		g.fill(cx + x0, cy + y0, cx + x1, cy + y1, c);
	}
}
