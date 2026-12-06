package amaguri.ultimatesurvival.client;

import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.net.MinigameResultPayload;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * ミニゲーム画面の土台。サブクラスは extractRenderState（描画）・tick・入力を書き、
 * 終わったら finish(success, score) を1回だけ呼ぶ。ESC は失敗。ゲーム中もワールドは止まらない。
 * 共通の見た目：drawFrame で画面中央のパネルと見出し「【種類】作る物」と下の操作説明を描く。
 */
public abstract class MinigameScreen extends Screen {
	public final int session;
	public final MinigameType type;
	public final float difficulty;
	public final int extra;
	public final String label;
	private final long openedAt = System.currentTimeMillis();
	private boolean finished = false;

	protected MinigameScreen(OpenMinigamePayload p) {
		super(Component.literal(p.label()));
		this.session = p.session();
		this.type = MinigameType.byName(p.gameType());
		this.difficulty = p.difficulty();
		this.extra = p.extra();
		this.label = p.label();
	}

	public long elapsedMillis() {
		return System.currentTimeMillis() - openedAt;
	}

	public boolean isFinished() {
		return finished;
	}

	/** 結果を送って閉じる（2回目以降は無視）。 */
	protected void finish(boolean success, float score) {
		if (finished) return;
		finished = true;
		ClientPlayNetworking.send(new MinigameResultPayload(session, success, score));
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() == this) mc.gui.setScreen(null);
	}

	@Override
	public void onClose() {
		finish(false, 0f);
	}

	@Override
	public void removed() {
		// 別画面に切り替わった・切断されたなど、結果を送らずに消えたら失敗にする
		if (!finished) {
			finished = true;
			ClientPlayNetworking.send(new MinigameResultPayload(session, false, 0f));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** パネルの左上・幅・高さ（中央寄せ）。 */
	protected int panelW() { return 300; }
	protected int panelH() { return 190; }
	protected int panelX() { return (width - panelW()) / 2; }
	protected int panelY() { return (height - panelH()) / 2; }

	/** 共通の枠：半透明の暗幕・パネル・見出し・下の操作説明（help）。 */
	protected void drawFrame(GuiGraphicsExtractor g, String help) {
		g.fill(0, 0, width, height, 0x88000000);
		int x = panelX(), y = panelY(), w = panelW(), h = panelH();
		g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF1A1208);
		g.fill(x, y, x + w, y + h, 0xF02B2116);
		g.fill(x, y, x + w, y + 18, 0xFFE8A33A);
		String head = "【" + (type == null ? "?" : type.jaName) + "】" + label;
		g.centeredText(font, head, x + w / 2, y + 5, 0xFF1A1208);
		if (help != null && !help.isEmpty()) g.centeredText(font, help, x + w / 2, y + h - 12, 0xFFD8CFC0);
	}
}
