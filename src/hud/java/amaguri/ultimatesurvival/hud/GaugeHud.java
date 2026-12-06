package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.BodyState;
import amaguri.ultimatesurvival.UsConfig;
import amaguri.ultimatesurvival.client.ClientState;
import amaguri.ultimatesurvival.net.ChallengeSyncPayload;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** 渇きゲージ・体温計・状態チップ・DAY/時計・手持ちのヒント。 */
public final class GaugeHud implements HudElement {
	private static float dispTemp = 0f;
	private static float dispThirst = 100f;
	private static ChallengeSyncPayload lastChallenge = null;
	private static long challengeAt = 0;

	// 水滴 9x9。O=縁（隣の色を暗くした色）B=本体 H=ハイライト S=影
	private static final String[] DROP = {
		"....O....",
		"...OBO...",
		"...OBO...",
		"..OBBBO..",
		".OBHBBBO.",
		".OBHBBBO.",
		".OBBBBSO.",
		"..OBBSO..",
		"...OOO...",
	};
	private static final String[] SUN = {
		"....y....",
		".y.yyy.y.",
		"..yyyyy..",
		".yyyyyyy.",
		"..yyyyy..",
		".y.yyy.y.",
		"....y....",
	};
	private static final String[] MOON = {
		"..mmm....",
		".mmm.....",
		"mmm......",
		"mmm......",
		"mmm......",
		".mmm.....",
		"..mmmmm..",
	};

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		Font font = mc.font;
		int w = g.guiWidth(), h = g.guiHeight();
		boolean body = !(mc.player.isCreative() || mc.player.isSpectator());
		boolean debug = mc.getDebugOverlay().showDebugScreen();

		var b = ClientState.body;
		dispThirst += (b.thirst() - dispThirst) * 0.25f;
		dispTemp += (b.temp() - dispTemp) * 0.18f;
		if (Math.abs(dispThirst - b.thirst()) < 0.05f) dispThirst = b.thirst();

		if (body) {
			thirst(g, mc, w, h);
			thermometer(g, font, w, h);
			hint(g, mc, font, w, h);
		}
		if (!debug) {
			dayAndClock(g, font);
			if (body) chips(g, font, b.flags(), b.stomachTicks());
		}
	}

	// ---- 渇き ----
	private void thirst(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
		float v = Math.max(0f, Math.min(UsConfig.THIRST_MAX, dispThirst));
		boolean low = ClientState.body.thirst() < 20f;
		boolean flash = low && ((System.currentTimeMillis() / 250L) & 1L) == 0L;
		// バニラ：満腹度は h-39。乗り物に乗ると満腹度の代わりに乗り物の体力（10個で1段）が出て、その上に空気の泡
		int rowY = h - 49;
		if (mc.player.getVehicle() instanceof net.minecraft.world.entity.LivingEntity mount) {
			int mountRows = Math.max(1, (int) Math.ceil(mount.getMaxHealth() / 20f));
			rowY = h - 39 - (mountRows - 1) * 10 - 10;
		}
		if (mc.player.getAirSupply() < mc.player.getMaxAirSupply() || mc.player.isUnderWater()) rowY -= 10;
		int right = w / 2 + 91 - 9;
		for (int i = 0; i < 10; i++) {
			int x = right - i * 8;
			float unit = v - i * 10f;
			int state = unit >= 10f ? 2 : (unit >= 5f ? 1 : 0); // 0=空 1=半分 2=満
			drop(g, x, rowY, state, flash, low);
		}
	}

	private static void drop(GuiGraphicsExtractor g, int x, int y, int state, boolean flash, boolean low) {
		int body = low ? (flash ? 0xFFFFFF : 0xFF6A5A) : 0x35A7FF;
		int hi = low ? 0xFFE0D8 : 0xBFE8FF;
		int shade = HudUtil.darken(body, 0.78f);
		int line = HudUtil.darken(body, 0.5f);
		int emptyBody = 0x3A3F4E, emptyLine = HudUtil.darken(emptyBody, 0.55f);
		int emptyHi = 0x505768;
		for (int j = 0; j < DROP.length; j++) {
			String row = DROP[j];
			for (int i = 0; i < row.length(); i++) {
				char c = row.charAt(i);
				if (c == '.') continue;
				boolean filled = state == 2 || (state == 1 && i >= 5);
				int rgb;
				if (filled) {
					rgb = switch (c) {
						case 'O' -> line;
						case 'H' -> hi;
						case 'S' -> shade;
						default -> body;
					};
				} else {
					rgb = switch (c) {
						case 'O' -> emptyLine;
						case 'H' -> emptyHi;
						default -> emptyBody;
					};
				}
				g.fill(x + i, y + j, x + i + 1, y + j + 1, 0xFF000000 | rgb);
			}
		}
	}

	/** バニラの左側（ハート・防具）の一番上のy。ハートは (最大体力+衝撃吸収)/20 の段数で上がり、防具があればさらに10上がる。 */
	private static int leftTop(Minecraft mc, int h) {
		var p = mc.player;
		int rows = (int) Math.ceil((p.getMaxHealth() + p.getAbsorptionAmount()) / 20f);
		rows = Math.max(1, rows);
		int rowH = Math.max(10 - (rows - 2), 3);
		int top = h - 39 - (rows - 1) * rowH;
		if (p.getArmorValue() > 0) top -= 10;
		return top;
	}

	// ---- 体温計 ----
	private void thermometer(GuiGraphicsExtractor g, Font font, int w, int hgt) {
		final int bw = 70, bh = 6;
		int x0 = w / 2 - 91 + 10;   // 左の「寒」ラベルぶんだけ右へ
		int y0 = leftTop(Minecraft.getInstance(), hgt) - 12;
		float t = Math.max(-100f, Math.min(100f, dispTemp));
		// 枠
		g.fill(x0 - 1, y0 - 1, x0 + bw + 1, y0 + bh + 1, 0xFF14141C);
		for (int i = 0; i < bw; i++) {
			float tv = (i + 0.5f) / bw * 200f - 100f;
			int rgb;
			if (tv < 0) rgb = HudUtil.lerp(0x7BD66F, 0x2F6BFF, -tv / 100f);
			else rgb = HudUtil.lerp(0x7BD66F, 0xFF3A2E, tv / 100f);
			g.fill(x0 + i, y0, x0 + i + 1, y0 + bh, 0xFF000000 | rgb);
		}
		// 目盛り（-100, -70, -40, 0, 40, 70, 100）
		int[] ticks = {-100, -70, -40, 0, 40, 70, 100};
		for (int tk : ticks) {
			int tx = x0 + Math.round((tk + 100) / 200f * bw);
			tx = Math.min(tx, x0 + bw - 1);
			int len = (tk == 0) ? 3 : 2;
			int col = tk == 0 ? 0xFFFFFFFF : 0xFFE9E9F2;
			g.fill(tx, y0 + bh, tx + 1, y0 + bh + len, 0xFF14141C);
			g.fill(tx, y0 - len, tx + 1, y0, col);
		}
		// 両端のラベル
		HudUtil.outlined(g, font, "寒", x0 - 11, y0 - 2, 1f, 0x6FB3FF, 0x0C1830, 255, false);
		HudUtil.outlined(g, font, "暑", x0 + bw + 3, y0 - 2, 1f, 0xFF7B6B, 0x300C0C, 255, false);
		// 針
		int nx = x0 + Math.round((t + 100) / 200f * bw);
		nx = Math.max(x0, Math.min(x0 + bw - 1, nx));
		g.fill(nx - 1, y0 - 5, nx + 2, y0 + bh + 5, 0xFF14141C);
		g.fill(nx, y0 - 4, nx + 1, y0 + bh + 4, 0xFFFFFFFF);
		g.fill(nx - 2, y0 - 6, nx + 3, y0 - 4, 0xFF14141C);
		g.fill(nx - 1, y0 - 5, nx + 2, y0 - 4, 0xFFFFFFFF);
	}

	// ---- ヒント ----
	private void hint(GuiGraphicsExtractor g, Minecraft mc, Font font, int w, int h) {
		List<String> lines = HintTable.hints(mc.player.getMainHandItem(), mc.player.getOffhandItem());
		if (lines.isEmpty()) return;
		float sc = 0.85f;
		int rowH = 10;
		int total = lines.size();
		int baseY = Math.min(h - 64, leftTop(mc, h) - 15) - total * rowH - 8;
		for (int i = 0; i < total; i++) {
			String s = lines.get(i);
			int tw = (int) (font.width(s) * sc);
			int bw = tw + 10;
			int x = w / 2 - bw / 2;
			int y = baseY + i * rowH;
			g.fill(x - 1, y - 1, x + bw + 1, y + rowH + 0, 0xFF1A1208);
			g.fill(x, y, x + bw, y + rowH - 1, 0xFF2E2418);
			g.fill(x, y, x + 3, y + rowH - 1, i == 0 ? 0xFFE8A33A : 0xFF8FB8E8);
			g.pose().pushMatrix();
			g.pose().translate(x + 6, y + 1.5f);
			g.pose().scale(sc, sc);
			g.text(font, s, 0, 0, 0xFFF4EBDA, false);
			g.pose().popMatrix();
		}
	}

	// ---- DAY と時計 ----
	private void dayAndClock(GuiGraphicsExtractor g, Font font) {
		ChallengeSyncPayload c = ClientState.challenge;
		if (c != lastChallenge) {
			lastChallenge = c;
			challengeAt = System.currentTimeMillis();
		}
		if (!c.running() && c.status() == 0) return;
		int x = 6, y = 6;
		float sc = 2.4f;
		String head;
		int rgb;
		int outline = 0x2A1608;
		switch (c.status()) {
			case 2 -> { head = "脱落…"; rgb = 0xFF5A4A; outline = 0x2A0A0A; }
			case 3 -> { head = "CLEAR!"; rgb = 0x7BFF8A; outline = 0x0A2A12; }
			default -> { head = "DAY " + Math.max(1, c.day()) + " / " + c.maxDay(); rgb = 0xFFD83A; }
		}
		HudUtil.outlined(g, font, head, x + 2, y + 2, sc, rgb, outline, 255, true);
		int hy = y + (int) (9 * sc) + 6;
		// 時計（dayFraction 0 = 6:00。次の同期までは進めて見せる）
		float ext = Math.min(40f, (System.currentTimeMillis() - challengeAt) / 50f) / UsConfig.DAY_TICKS;
		float frac = c.dayFraction() + ext;
		float hours = (6f + frac * 24f) % 24f;
		int hh = (int) hours;
		int mm = (int) ((hours - hh) * 60f);
		String time = String.format("%02d:%02d", hh, mm);
		boolean day = hours >= 6f && hours < 18f;
		int bw = font.width(time) + 22;
		g.fill(x, hy, x + bw + 2, hy + 14, 0xFF14101C);
		g.fill(x + 1, hy + 1, x + bw + 1, hy + 13, day ? 0xFF3A6EA8 : 0xFF241E48);
		HudUtil.bitmap(g, day ? SUN : MOON, x + 4, hy + 3, ch -> ch == 'y' ? 0xFFFFD83A : (ch == 'm' ? 0xFFE8EEFF : 0));
		g.text(font, time, x + 17, hy + 3, 0xFFFFFFFF, true);
	}

	// ---- 状態チップ ----
	private void chips(GuiGraphicsExtractor g, Font font, int f, int stomachTicks) {
		int x = 6;
		int y = 6 + (int) (9 * 2.4f) + 6 + 14 + 6;
		if ((f & BodyState.FLAG_HEATSTROKE) != 0) y = chip(g, font, x, y, "熱中症", 0xC9252B, true);
		else if ((f & BodyState.FLAG_HEAT_FATIGUE) != 0) y = chip(g, font, x, y, "熱疲労", 0xE5532D, true);
		else if ((f & BodyState.FLAG_HOT) != 0) y = chip(g, font, x, y, "暑い", 0xE8892A, true);
		if ((f & BodyState.FLAG_SEVERE_COLD) != 0) y = chip(g, font, x, y, "重度の低体温", 0x5B3FB8, true);
		else if ((f & BodyState.FLAG_HYPOTHERMIA) != 0) y = chip(g, font, x, y, "低体温", 0x2F63C4, true);
		else if ((f & BodyState.FLAG_COLD) != 0) y = chip(g, font, x, y, "寒い", 0x3F8FE0, true);
		if ((f & BodyState.FLAG_STOMACH) != 0) {
			long since = ClientState.bodyReceivedAt == 0 ? 0 : System.currentTimeMillis() - ClientState.bodyReceivedAt;
			int ticks = Math.max(0, stomachTicks - (int) Math.min(1000L, since) / 50);
			int sec = ticks / 20;
			y = chip(g, font, x, y, String.format("腹痛 %d:%02d", sec / 60, sec % 60), 0x6BA82E, true);
		}
		if ((f & BodyState.FLAG_WET) != 0) y = chip(g, font, x, y, "濡れ", 0x2E9DB5, true);
		if ((f & BodyState.FLAG_NEAR_FIRE) != 0) chip(g, font, x, y, "焚き火であたたかい", 0xF2B93A, false);
	}

	private static int chip(GuiGraphicsExtractor g, Font font, int x, int y, String text, int rgb, boolean lightText) {
		int w = font.width(text) + 9;
		g.fill(x, y, x + w + 2, y + 13, 0xFF000000 | HudUtil.darken(rgb, 0.45f));
		g.fill(x + 1, y + 1, x + w + 1, y + 12, 0xFF000000 | rgb);
		g.text(font, text, x + 5, y + 2, lightText ? 0xFFFFFFFF : 0xFF2A1608, lightText);
		return y + 15;
	}
}
