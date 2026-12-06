package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.BodyState;
import amaguri.ultimatesurvival.client.ClientState;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 画面の端の効果：熱疲労以上=赤くゆらぐ、低体温以上=霜の白い縁、腹痛=緑がかった縁。 */
public final class EffectsHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		if (mc.player.isCreative() || mc.player.isSpectator()) return;
		int f = ClientState.body.flags();
		int w = g.guiWidth(), h = g.guiHeight();
		float t = (System.currentTimeMillis() % 100000L) / 1000f;

		if ((f & BodyState.FLAG_STOMACH) != 0) {
			float pulse = 0.7f + 0.3f * (float) Math.sin(t * 1.6);
			edge(g, w, h, 0x6FB82E, 0.30f * pulse, 26, 0f, t);
		}
		if ((f & (BodyState.FLAG_HEATSTROKE | BodyState.FLAG_HEAT_FATIGUE)) != 0) {
			boolean stroke = (f & BodyState.FLAG_HEATSTROKE) != 0;
			edge(g, w, h, 0xE02418, stroke ? 0.50f : 0.34f, stroke ? 40 : 30, stroke ? 1.0f : 0.6f, t);
		}
		if ((f & (BodyState.FLAG_HYPOTHERMIA | BodyState.FLAG_SEVERE_COLD)) != 0) {
			boolean severe = (f & BodyState.FLAG_SEVERE_COLD) != 0;
			edge(g, w, h, 0xE6F4FF, severe ? 0.62f : 0.44f, severe ? 44 : 32, 0.15f, t);
		}
	}

	/**
	 * 四辺に外側ほど濃い帯を重ねる。wobble>0 で厚みが波打つ。
	 * thick は最大の厚み(px)、maxAlpha は一番外側の不透明度。
	 */
	private static void edge(GuiGraphicsExtractor g, int w, int h, int rgb, float maxAlpha, int thick, float wobble, float t) {
		int step = 2;
		int n = thick / step;
		for (int i = 0; i < n; i++) {
			float k = 1f - (float) i / n;
			float a = maxAlpha * k * k;
			int y0 = i * step;
			int x0 = i * step;
			// 上下
			float wt = 1f + wobble * 0.35f * (float) Math.sin(t * 2.3 + i * 0.35);
			int alpha = (int) (255 * Math.min(1f, a * wt));
			if (alpha < 4) continue;
			int col = HudUtil.argb(alpha, rgb);
			g.fill(0, y0, w, y0 + step, col);
			g.fill(0, h - y0 - step, w, h - y0, col);
			float wl = 1f + wobble * 0.35f * (float) Math.sin(t * 2.0 + i * 0.4 + 1.7);
			int alpha2 = (int) (255 * Math.min(1f, a * wl));
			if (alpha2 < 4) continue;
			int col2 = HudUtil.argb(alpha2, rgb);
			g.fill(x0, y0 + step, x0 + step, h - y0 - step, col2);
			g.fill(w - x0 - step, y0 + step, w - x0, h - y0 - step, col2);
		}
	}
}
