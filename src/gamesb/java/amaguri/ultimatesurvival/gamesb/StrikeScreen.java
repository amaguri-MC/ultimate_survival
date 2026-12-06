package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** 火打ち：振り子が中央の帯に来たらスペースで火花。火花ごとに extra% で着火。8回まで。 */
public final class StrikeScreen extends GameBase {
	private static final int MAX_ATTEMPTS = 8;
	private static final float SPARK_FLIGHT = 0.4f;

	private final float speed;
	private final float halfWidth;
	private int used;
	private boolean busy;
	private float resolveIn;
	private boolean willIgnite;
	private float hitAnim;
	private float flameT = -1f;
	private String msg = "";
	private float msgT;

	public StrikeScreen(OpenMinigamePayload p) {
		super(p);
		float d = difficultyClamped();
		this.speed = Ui.lerp(2.8f, 5.0f, d);
		this.halfWidth = Ui.lerp(0.10f, 0.045f, d);
	}

	private float needle() {
		return 0.5f + 0.5f * (float) Math.sin(now() * speed);
	}

	@Override protected String goal() { return "火打ち石で火花を散らして、火口に火をつける（着火率 " + Math.max(0, Math.min(100, extra)) + "%）"; }

	@Override protected String[] help() {
		return new String[] { "スペース／クリック：針が緑の帯の中のときに打つ", "打つのは8回まで。帯を外すと火花が出ずに1回むだになる" };
	}

	private void strike() {
		if (busy || ended() || used >= MAX_ATTEMPTS) return;
		used++;
		hitAnim = 0.18f;
		boolean good = Math.abs(needle() - 0.5f) <= halfWidth;
		int sx = panelX() + 78, sy = top() + 96;
		if (good) {
			Ui.play(SoundEvents.FLINTANDSTEEL_USE, 1.3f, 0.7f);
			Ui.play(SoundEvents.STONE_HIT, 1.0f, 0.8f);
			busy = true;
			resolveIn = SPARK_FLIGHT;
			willIgnite = rng.nextInt(100) < Math.max(0, Math.min(100, extra));
			int tx = panelX() + 250, ty = top() + 104;
			for (int i = 0; i < 9; i++) {
				float vx = (tx - sx) / SPARK_FLIGHT + (rng.nextFloat() - 0.5f) * 30f;
				float vy = (ty - sy) / SPARK_FLIGHT - 60f + (rng.nextFloat() - 0.5f) * 30f;
				particle(sx, sy, vx, vy, 150f, SPARK_FLIGHT * 0.9f, i % 2 == 0 ? 0xFFE060 : 0xFFA030, 2f);
			}
			shake(1.5f, 150);
			flash(0xFFD060, 150);
			msg = "火花！";
		} else {
			Ui.play(SoundEvents.STONE_HIT, 0.7f, 0.6f);
			shake(2f, 200);
			msg = "空振り…";
			for (int i = 0; i < 3; i++) particle(sx, sy, (rng.nextFloat() - 0.5f) * 40f, -20f * rng.nextFloat(), 80f, 0.3f, 0x888888, 1f);
		}
		msgT = 0.8f;
		if (!good && used >= MAX_ATTEMPTS) end(false, 0f);
	}

	@Override
	protected void onKey(int key, boolean down) {
		if (down && key == GLFW.GLFW_KEY_SPACE) strike();
	}

	@Override
	protected void onMouseDown(double x, double y, int button) {
		if (button == 0) strike();
	}

	@Override
	protected void update(float dt) {
		if (hitAnim > 0) hitAnim -= dt;
		if (msgT > 0) msgT -= dt;
		int tx = panelX() + 250, ty = top() + 104;
		if (busy) {
			resolveIn -= dt;
			if (resolveIn <= 0f) {
				busy = false;
				if (willIgnite) {
					flameT = 0f;
					Ui.play(SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
					msg = "着火！";
					msgT = 1f;
					end(true, 1f);
				} else {
					Ui.play(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.3f);
					msg = "煙だけ…つかなかった";
					msgT = 1f;
					for (int i = 0; i < 10; i++) particle(tx + (rng.nextFloat() - 0.5f) * 10f, ty - 4f, (rng.nextFloat() - 0.5f) * 10f, -25f - rng.nextFloat() * 20f, -5f, 1.2f, 0x9A9A9A, 3f);
					if (used >= MAX_ATTEMPTS) end(false, 0f);
				}
			}
		}
		if (flameT >= 0f) {
			flameT += dt;
			if (rng.nextFloat() < dt * 30f) particle(tx + (rng.nextFloat() - 0.5f) * 14f, ty - 10f, (rng.nextFloat() - 0.5f) * 10f, -40f, -20f, 0.5f, 0xFFB030, 2f);
		}
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		int x = gx(), w = gw(), t = top();
		// 振り子（針）
		Ui.text(g, font, "タイミング", x, t + 2, Ui.PAPER);
		Ui.band(g, x, t + 14, w, 14, 0.5f - halfWidth, 0.5f + halfWidth, needle());
		// 作業台
		Ui.board(g, x, t + 40, x + w, bottom());
		int sx = panelX() + 78, sy = t + 96;
		// 火打ち石
		Ui.disc(g, sx, sy + 6, 9, 0xFF6A6A70);
		Ui.disc(g, sx - 2, sy + 4, 6, 0xFF8A8A92);
		// ナイフ（打つとき下がる）
		int kd = hitAnim > 0 ? 8 : 0;
		g.fill(sx - 30, sy - 22 + kd, sx - 4, sy - 16 + kd, 0xFFC8CCD0);
		g.fill(sx - 4, sy - 22 + kd, sx + 2, sy - 16 + kd, 0xFF9AA0A6);
		g.fill(sx - 52, sy - 23 + kd, sx - 30, sy - 15 + kd, 0xFF4A2E18);
		// 火口（ほぐした繊維の山）
		int tx = panelX() + 250, ty = t + 104;
		for (int i = 0; i < 14; i++) {
			int dx = (int) (Math.sin(i * 2.1) * 14);
			int dy = -(int) (Math.abs(Math.cos(i * 1.3)) * 8);
			g.fill(tx + dx - 5, ty + dy, tx + dx + 5, ty + dy + 2, i % 2 == 0 ? 0xFFD8B070 : 0xFFB08848);
		}
		g.fill(tx - 20, ty + 2, tx + 20, ty + 5, 0xFF8A6A40);
		if (flameT >= 0f) {
			float fl = Math.min(1f, flameT * 3f);
			int h = (int) (28 * fl);
			for (int r = 0; r < h; r += 2) {
				int hw = Math.max(1, (int) ((h - r) * 0.3f + Math.sin(now() * 18 + r) * 1.5));
				g.fill(tx - hw, ty - 4 - r, tx + hw, ty - 2 - r, r < h / 2 ? 0xFFFFD040 : 0xFFE87020);
			}
		}
		// 残り回数
		Ui.text(g, font, "残り", x + 6, bottom() - 14, Ui.PAPER);
		for (int i = 0; i < MAX_ATTEMPTS; i++) {
			int dx = x + 34 + i * 12;
			Ui.rect(g, dx, bottom() - 13, dx + 8, bottom() - 5, i < used ? 0xFF3A2A1A : 0xFFFFD060, Ui.LINE);
		}
		if (msgT > 0) Ui.ctext(g, font, msg, panelX() + panelW() / 2, t + 60, msgT > 0.3f ? 0xFFFFE070 : 0xFFB0A080);
	}
}
