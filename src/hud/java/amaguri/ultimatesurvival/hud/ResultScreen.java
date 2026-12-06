package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.client.ClientState;
import amaguri.ultimatesurvival.net.ResultPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 記録画面（全画面）。閉じる/ESC で ClientState.result = null。 */
public final class ResultScreen extends Screen {
	private final ResultPayload data;
	private final long openedAt = System.currentTimeMillis();

	public ResultScreen(ResultPayload data) {
		super(Component.literal("記録"));
		this.data = data;
	}

	public ResultPayload data() {
		return data;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("閉じる"), b -> onClose())
			.bounds(width / 2 - 60, height - 34, 120, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (ClientState.result == data) ClientState.result = null;
		Minecraft.getInstance().gui.setScreen(null);
	}

	@Override
	public void removed() {
		if (ClientState.result == data) ClientState.result = null;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		boolean ok = data.cleared();
		g.fillGradient(0, 0, width, height, ok ? 0xF0402A00 : 0xF01E0A0C, ok ? 0xF0A8620C : 0xF05A1414);
		long age = System.currentTimeMillis() - openedAt;
		float pop = Math.min(1f, age / 350f);
		float u = pop - 1f;
		float ease = 1f + 2.70158f * u * u * u + 1.70158f * u * u;

		String title = ok ? "CLEAR!" : "脱落…";
		float ts = 5f * (0.3f + 0.7f * ease);
		int tw = font.width(title);
		HudUtil.outlined(g, font, title, width / 2f - tw * ts / 2f, 18 + (5f - ts) * 4f, ts,
			ok ? 0x7BFF8A : 0xFF5A4A, ok ? 0x0A2A12 : 0x2A0A0A, 255, true);

		String reached = (ok ? "生き延びた！ " : "到達日 ") + "DAY " + data.dayReached() + " / " + ClientState.challenge.maxDay();
		int rw = font.width(reached);
		HudUtil.outlined(g, font, reached, width / 2f - rw * 2f / 2f, 18 + 45 + 8, 2f, 0xFFD83A, 0x2A1608, 255, true);

		int n = Math.min(data.labels().size(), data.values().size());
		int top = 18 + 45 + 8 + 24 + 10;
		int avail = height - 44 - top;
		int rowH = Math.max(10, Math.min(18, n == 0 ? 18 : avail / n));
		int rowW = Math.min(300, width - 40);
		int x = (width - rowW) / 2;
		for (int i = 0; i < n; i++) {
			int y = top + i * rowH;
			int bg = (i & 1) == 0 ? 0xFF1C1424 : 0xFF2C2038;
			g.fill(x - 1, y, x + rowW + 1, y + rowH - 1, 0xFF0C0810);
			g.fill(x, y + 1, x + rowW, y + rowH - 2, bg);
			g.fill(x, y + 1, x + 4, y + rowH - 2, i % 3 == 0 ? 0xFFE8A33A : (i % 3 == 1 ? 0xFF4FB4E8 : 0xFFE85A7A));
			int ty = y + (rowH - 9) / 2;
			g.text(font, data.labels().get(i), x + 10, ty, 0xFFF0E8D8, true);
			String v = data.values().get(i);
			g.text(font, v, x + rowW - 8 - font.width(v), ty, 0xFFFFE066, true);
		}
	}
}
