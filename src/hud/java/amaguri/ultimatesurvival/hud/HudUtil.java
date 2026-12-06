package amaguri.ultimatesurvival.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 描画の小道具（縁取り文字・色の計算・ドット絵）。 */
final class HudUtil {
	private HudUtil() {}

	static final int[][] DIR8 = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

	static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	static int darken(int rgb, float k) {
		int r = (int) (((rgb >> 16) & 0xFF) * k), gr = (int) (((rgb >> 8) & 0xFF) * k), b = (int) ((rgb & 0xFF) * k);
		return (r << 16) | (gr << 8) | b;
	}

	static int lerp(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int gr = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return (r << 16) | (gr << 8) | bl;
	}

	/**
	 * 縁取り文字。座標は文字の左上（画面px）、scale は文字の拡大率。縁は 1 フォントpx 幅を 8 方向（thick なら 2 周）。
	 */
	static void outlined(GuiGraphicsExtractor g, Font font, String s, float x, float y, float scale,
			int rgb, int outlineRgb, int alpha, boolean thick) {
		int inner = argb(alpha, rgb);
		int outer = argb(alpha, outlineRgb);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		if (thick) {
			for (int[] d : DIR8) g.text(font, s, d[0] * 2, d[1] * 2, outer, false);
			g.text(font, s, -2, -1, outer, false);
			g.text(font, s, 2, -1, outer, false);
			g.text(font, s, -2, 1, outer, false);
			g.text(font, s, 2, 1, outer, false);
			g.text(font, s, -1, -2, outer, false);
			g.text(font, s, 1, -2, outer, false);
			g.text(font, s, -1, 2, outer, false);
			g.text(font, s, 1, 2, outer, false);
		}
		for (int[] d : DIR8) g.text(font, s, d[0], d[1], outer, false);
		g.text(font, s, 0, 0, inner, false);
		g.pose().popMatrix();
	}

	/** ドット絵を描く。rows の各文字を palette(ch) の色で fill する。'.' は透明。 */
	static void bitmap(GuiGraphicsExtractor g, String[] rows, int x, int y, java.util.function.IntUnaryOperator palette) {
		for (int j = 0; j < rows.length; j++) {
			String row = rows[j];
			for (int i = 0; i < row.length(); i++) {
				char c = row.charAt(i);
				if (c == '.') continue;
				int col = palette.applyAsInt(c);
				if (col == 0) continue;
				g.fill(x + i, y + j, x + i + 1, y + j + 1, col);
			}
		}
	}
}
