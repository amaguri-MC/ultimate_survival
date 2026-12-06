package amaguri.ultimatesurvival.gamesb.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/** gamesb 共通の描画・音の部品。fill と text だけで描く。 */
public final class Ui {
	private Ui() {}

	public static final int WOOD = 0xFFB08A58;
	public static final int WOOD_DARK = 0xFF8A6A40;
	public static final int LINE = 0xFF3B2512;
	public static final int TRACK = 0xFF2A1D10;
	public static final int GOOD = 0xFF6FBF4A;
	public static final int WARN = 0xFFE0A030;
	public static final int BAD = 0xFFD0503A;
	public static final int PAPER = 0xFFF2E3C2;

	public static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : (v > hi ? hi : v);
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	public static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	/** クライアントで効果音を鳴らす。 */
	public static void play(SoundEvent ev, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, volume));
	}

	/** 縁取り付き文字（左端 x）。 */
	public static void text(GuiGraphicsExtractor g, Font f, String s, int x, int y, int color) {
		g.text(f, s, x - 1, y, 0xFF1A1208, false);
		g.text(f, s, x + 1, y, 0xFF1A1208, false);
		g.text(f, s, x, y - 1, 0xFF1A1208, false);
		g.text(f, s, x, y + 1, 0xFF1A1208, false);
		g.text(f, s, x, y, color, false);
	}

	/** 縁取り付き文字（中央 cx）。 */
	public static void ctext(GuiGraphicsExtractor g, Font f, String s, int cx, int y, int color) {
		text(g, f, s, cx - f.width(s) / 2, y, color);
	}

	/** 拡大した縁取り文字（中央 cx, 縦中央 cy）。 */
	public static void bigText(GuiGraphicsExtractor g, Font f, String s, int cx, int cy, float scale, int color) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		ctext(g, f, s, 0, -f.lineHeight / 2, color);
		g.pose().popMatrix();
	}

	/** 枠付きの四角。 */
	public static void rect(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int fill, int border) {
		g.fill(x0, y0, x1, y1, border);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
	}

	/** 土色の板。 */
	public static void board(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
		rect(g, x0, y0, x1, y1, WOOD, LINE);
		for (int y = y0 + 8; y < y1 - 1; y += 8) g.fill(x0 + 1, y, x1 - 1, y + 1, WOOD_DARK);
	}

	/** 塗りつぶした円。 */
	public static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int hw = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
			g.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, color);
		}
	}

	/** 円の輪（点線）。 */
	public static void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int dots, int color) {
		for (int i = 0; i < dots; i++) {
			double a = Math.PI * 2 * i / dots;
			int x = cx + (int) Math.round(Math.cos(a) * r);
			int y = cy + (int) Math.round(Math.sin(a) * r);
			g.fill(x - 1, y - 1, x + 1, y + 1, color);
		}
	}

	/** 回転した棒（見下ろし用）。angle はラジアン、軸方向。 */
	public static void bar(GuiGraphicsExtractor g, float cx, float cy, double angle, int len, int thick, int color) {
		double c = Math.cos(angle), s = Math.sin(angle);
		int h = thick / 2;
		for (int d = -len / 2; d <= len / 2; d += 2) {
			int x = Math.round((float) (cx + c * d));
			int y = Math.round((float) (cy + s * d));
			g.fill(x - h, y - h, x - h + thick, y - h + thick, color);
		}
	}

	/** 横の帯付きゲージ。lo,hi,value は 0..1。 */
	public static void band(GuiGraphicsExtractor g, int x, int y, int w, int h, float lo, float hi, float value) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LINE);
		g.fill(x, y, x + w, y + h, TRACK);
		g.fill(x + Math.round(w * lo), y, x + Math.round(w * hi), y + h, GOOD);
		int nx = x + Math.round(w * clamp(value, 0f, 1f));
		g.fill(nx - 2, y - 3, nx + 2, y + h + 3, 0xFF1A1208);
		g.fill(nx - 1, y - 2, nx + 1, y + h + 2, 0xFFFFF2D0);
	}

	/** 縦の帯付きゲージ（下が0、上が1）。 */
	public static void vband(GuiGraphicsExtractor g, int x, int y, int w, int h, float lo, float hi, float value) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LINE);
		g.fill(x, y, x + w, y + h, TRACK);
		g.fill(x, y + h - Math.round(h * hi), x + w, y + h - Math.round(h * lo), GOOD);
		int ny = y + h - Math.round(h * clamp(value, 0f, 1f));
		g.fill(x - 3, ny - 2, x + w + 3, ny + 2, 0xFF1A1208);
		g.fill(x - 2, ny - 1, x + w + 2, ny + 1, 0xFFFFF2D0);
	}

	/** 進み具合のバー。frac は 0..1。 */
	public static void progress(GuiGraphicsExtractor g, int x, int y, int w, int h, float frac, int color) {
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LINE);
		g.fill(x, y, x + w, y + h, TRACK);
		g.fill(x, y, x + Math.round(w * clamp(frac, 0f, 1f)), y + h, color);
	}
}
