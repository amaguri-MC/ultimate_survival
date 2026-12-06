package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** 弓きり：A/D を交互に素早く。回転の速さを帯に保つと熱が溜まる。速すぎると紐が外れる（3回で失敗）。 */
public final class DrillScreen extends GameBase {
	private static final float MAX_SPEED = 9f;
	private static final float CENTER = 4.5f;
	private static final float HEAT_SECONDS = 12f;
	private static final float COOL_RATE = 0.06f;
	private static final int MAX_SLIPS = 3;
	private static final float LOCK_SECONDS = 0.8f;

	private final float lo, hi, slipAt, timeLimit;
	private int lastKey;
	private float lastStrokeAt = -10f;
	private float speed;
	private float heat;
	private int slips;
	private float lock;
	private float bowPos;
	private float bowTarget;
	private float spin;
	private float smokeAcc;
	private String msg = "";
	private float msgT;

	public DrillScreen(OpenMinigamePayload p) {
		super(p);
		float d = difficultyClamped();
		float half = Ui.lerp(1.2f, 0.6f, d);
		this.lo = CENTER - half;
		this.hi = CENTER + half;
		this.slipAt = hi + Ui.lerp(1.5f, 0.8f, d);
		this.timeLimit = Ui.lerp(40f, 28f, d);
	}

	@Override protected String goal() { return "弓きりで板をこすり、熱をためて火種をつくる"; }

	@Override protected String[] help() {
		return new String[] { "A と D を交互に素早く押す（同じキーの連打は無効）", "速さを緑の帯に保つと熱がたまる。速すぎると紐が外れる（3回で失敗）" };
	}

	@Override
	protected void onKey(int key, boolean down) {
		if (!down || lock > 0f) return;
		int k = key == GLFW.GLFW_KEY_A ? 1 : (key == GLFW.GLFW_KEY_D ? 2 : 0);
		if (k == 0) return;
		if (k == lastKey) {
			msg = "交互に！";
			msgT = 0.5f;
			return;
		}
		lastKey = k;
		float t = now();
		float gap = t - lastStrokeAt;
		lastStrokeAt = t;
		float inst = gap > 0.02f ? Math.min(MAX_SPEED + 3f, 1f / gap) : MAX_SPEED + 3f;
		speed = speed <= 0f ? inst * 0.6f : speed * 0.5f + inst * 0.5f;
		bowTarget = k == 1 ? -1f : 1f;
		spin += 1f;
		Ui.play(SoundEvents.WOOD_HIT, 0.7f + 0.08f * Math.min(speed, 8f), 0.35f);
		if (speed > slipAt) slip();
	}

	private void slip() {
		slips++;
		speed = 0f;
		lastKey = 0;
		lock = LOCK_SECONDS;
		heat = Math.max(0f, heat - 0.10f);
		msg = "紐が外れた！";
		msgT = 1f;
		shake(3f, 300);
		flash(0xD04020, 250);
		Ui.play(SoundEvents.BAMBOO_HIT, 0.6f, 0.9f);
		Ui.play(SoundEvents.ANVIL_LAND, 1.8f, 0.3f);
		int bx = panelX() + panelW() / 2, by = top() + 70;
		for (int i = 0; i < 8; i++) particle(bx, by, (rng.nextFloat() - 0.5f) * 120f, -40f * rng.nextFloat(), 200f, 0.6f, 0xD8C8A0, 2f);
		if (slips >= MAX_SLIPS) end(false, 0f);
	}

	@Override
	protected void update(float dt) {
		if (lock > 0f) lock -= dt;
		if (msgT > 0f) msgT -= dt;
		// 最後の一漕ぎからの間隔で速さが落ちる
		float since = now() - lastStrokeAt;
		if (since > 0.25f) speed = Math.min(speed, 1f / since);
		if (speed < 0.2f) speed = 0f;
		bowPos += (bowTarget - bowPos) * Math.min(1f, dt * 14f);
		if (lock <= 0f && speed >= lo && speed <= hi) {
			heat += dt / HEAT_SECONDS;
		} else if (speed < lo) {
			heat -= COOL_RATE * dt;
		}
		heat = Ui.clamp(heat, 0f, 1f);
		int bx = panelX() + panelW() / 2, by = top() + 98;
		// 煙→赤い粉
		if (heat > 0.08f) {
			smokeAcc += dt * (4f + 20f * heat) * (speed > 0f ? 1f : 0.3f);
			while (smokeAcc >= 1f) {
				smokeAcc -= 1f;
				boolean red = heat > 0.5f && rng.nextFloat() < heat;
				particle(bx + (rng.nextFloat() - 0.5f) * 6f, by - 4f, (rng.nextFloat() - 0.5f) * 14f, -18f - rng.nextFloat() * 18f, -4f, 1.1f, red ? 0xE04020 : 0xA8A8A8, red ? 1f : 2f);
			}
		}
		if (heat >= 1f) {
			Ui.play(SoundEvents.FIRECHARGE_USE, 1.4f, 0.5f);
			end(true, 1f);
			return;
		}
		if (now() >= timeLimit) end(false, 0f);
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		int x = gx(), w = gw(), t = top();
		Ui.text(g, font, "回転の速さ", x, t + 2, Ui.PAPER);
		Ui.band(g, x, t + 14, w, 12, lo / MAX_SPEED, hi / MAX_SPEED, speed / MAX_SPEED);
		g.fill(x + Math.round(w * slipAt / MAX_SPEED), t + 12, x + Math.round(w * slipAt / MAX_SPEED) + 1, t + 28, 0xFFFF5040);
		Ui.board(g, x, t + 36, x + w, bottom());
		int cx = panelX() + panelW() / 2, by = t + 98;
		// 火きり板
		g.fill(cx - 50, by, cx + 50, by + 12, 0xFF6A4524);
		g.fill(cx - 50, by, cx + 50, by + 2, 0xFF8A6034);
		g.fill(cx - 6, by, cx + 6, by + 4, 0xFF1E1208);
		// 赤い粉の山（熱に応じて光る）
		int dust = (int) (heat * 8f);
		if (dust > 0) g.fill(cx - 3 - dust / 2, by - dust / 2 - 1, cx + 3 + dust / 2, by, heat > 0.5f ? 0xFFE04020 : 0xFF5A3A28);
		// 心棒（回転の縞）
		int sy0 = by - 52;
		for (int r = 0; r < 52; r += 4) {
			boolean a = ((int) (spin + r / 4) & 1) == 0;
			g.fill(cx - 3, sy0 + r, cx + 3, sy0 + r + 4, a ? 0xFFC8A068 : 0xFFA88048);
		}
		// 弓（左右に動く）
		int bowX = cx + Math.round(bowPos * 26f);
		int bowY = sy0 + 20;
		g.fill(cx - 36 + Math.round(bowPos * 26f), bowY - 1, cx + 36 + Math.round(bowPos * 26f), bowY + 1, lock > 0f ? 0xFFFF6A50 : 0xFFE8D8B0);
		g.fill(bowX - 40, bowY - 3, bowX - 36, bowY + 3, 0xFF5A3A1A);
		g.fill(bowX + 36, bowY - 3, bowX + 40, bowY + 3, 0xFF5A3A1A);
		g.fill(bowX - 36, bowY - 4, bowX + 36, bowY - 2, 0xFF7A5230);
		// 手の持ち手
		g.fill(cx - 8, sy0 - 6, cx + 8, sy0, 0xFF5A3A1A);
		// 熱ゲージ
		Ui.text(g, font, "熱", x + 6, bottom() - 24, Ui.PAPER);
		Ui.progress(g, x + 22, bottom() - 22, w - 34, 8, heat, Ui.argb(255, heat > 0.5f ? 0xE04020 : 0xC87028));
		// 失敗回数
		Ui.text(g, font, "紐外れ", x + 6, t + 42, Ui.PAPER);
		for (int i = 0; i < MAX_SLIPS; i++) {
			int dx = x + 44 + i * 12;
			Ui.rect(g, dx, t + 43, dx + 8, t + 51, i < slips ? Ui.BAD : 0xFF3A2A1A, Ui.LINE);
		}
		if (lastKey != 0 || lock > 0f) Ui.text(g, font, lastKey == 1 ? "A" : (lastKey == 2 ? "D" : ""), x + w - 14, t + 42, Ui.PAPER);
		int left = Math.max(0, (int) Math.ceil(timeLimit - now()));
		Ui.text(g, font, "残り" + left + "秒", x + w - 62, t + 56, left <= 5 ? 0xFFFF8060 : Ui.PAPER);
		if (msgT > 0f) Ui.ctext(g, font, msg, cx, t + 66, 0xFFFFE070);
	}
}
