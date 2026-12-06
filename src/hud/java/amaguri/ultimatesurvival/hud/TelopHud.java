package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.client.ClientState;
import amaguri.ultimatesurvival.net.TelopPayload;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 大テロップ。ClientState.TELOPS から1つずつ取り出して、ポップして入り、ゆっくり消える。 */
public final class TelopHud implements HudElement {
	private static TelopPayload current = null;
	private static long startMs = 0;

	private static final int OUTLINE = 0x1A1020;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			current = null;
			return;
		}
		long now = System.currentTimeMillis();
		if (current != null && now - startMs >= dur(current)) current = null;
		if (current == null) {
			TelopPayload next = ClientState.TELOPS.pollFirst();
			if (next == null) return;
			current = next;
			startMs = now;
		}
		if (mc.gui.hud.isHidden()) return;

		TelopPayload p = current;
		long dur = dur(p);
		long age = now - startMs;
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();

		// ポップ（0.3秒でオーバーシュートして入る）
		float popT = Math.min(1f, age / 300f);
		float pop = 0.25f + 0.75f * easeOutBack(popT);
		// ゆっくり消える（最後の 40%、最大1.6秒）
		long fadeLen = Math.min(1600L, (long) (dur * 0.4f));
		float fade = age > dur - fadeLen ? Math.max(0f, (dur - age) / (float) fadeLen) : 1f;
		int alpha = (int) (255 * fade);
		if (alpha < 6) return;
		float rise = (1f - fade) * -8f;

		float mainScale = 4f;
		int mw = font.width(p.main());
		float maxW = w * 0.88f;
		if (mw * mainScale > maxW) mainScale = Math.max(1.5f, maxW / Math.max(1, mw));
		float s = mainScale * pop;
		float cx = w / 2f;
		float cy = h * 0.34f + rise;
		int rgb = p.color() & 0xFFFFFF;

		// 帯（ポップに合わせて横に広がる不透明の帯）
		float bandH = 9 * mainScale + 22;
		int bandW = (int) ((mw * mainScale + 60) * Math.min(1f, popT * 1.4f));
		if (bandW > 0) {
			int by0 = (int) (cy - bandH / 2f), by1 = (int) (cy + bandH / 2f);
			g.fill((int) cx - bandW / 2, by0 - 2, (int) cx + bandW / 2, by1 + 2, HudUtil.argb(alpha, 0x0E0A14));
			g.fill((int) cx - bandW / 2, by0, (int) cx + bandW / 2, by1, HudUtil.argb((int) (alpha * 0.92f), HudUtil.darken(rgb, 0.38f)));
		}

		float tx = cx - (mw * s) / 2f;
		float ty = cy - (9 * s) / 2f;
		HudUtil.outlined(g, font, p.main(), tx, ty, s, rgb, OUTLINE, alpha, true);

		String sub = p.sub();
		if (sub != null && !sub.isEmpty()) {
			float ss = Math.min(1.6f, (w * 0.8f) / Math.max(1, font.width(sub))) * (0.6f + 0.4f * pop);
			float sx = cx - (font.width(sub) * ss) / 2f;
			float sy = cy + bandH / 2f + 8f;
			HudUtil.outlined(g, font, sub, sx, sy, ss, 0xFFFFFF, OUTLINE, alpha, false);
		}
	}

	private static long dur(TelopPayload p) {
		return Math.max(800L, p.ticks() * 50L);
	}

	private static float easeOutBack(float t) {
		float c1 = 1.70158f, c3 = c1 + 1f;
		float u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}
}
