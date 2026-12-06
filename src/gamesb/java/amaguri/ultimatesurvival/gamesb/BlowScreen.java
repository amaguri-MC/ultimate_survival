package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** 吹く：スペース長押しで息を吹く。火の強さを帯に保って火種を育てる（帯の中で約15秒で100%）。 */
public final class BlowScreen extends GameBase {
	private static final float FULL_SECONDS = 15f;
	private static final float RISE = 0.55f;
	private static final float FALL = 0.35f;
	private static final float BREATH_DRAIN = 0.35f;
	private static final float BREATH_REGEN = 0.25f;
	private static final float BREATH_RESUME = 0.25f;
	private static final float OFF_BAND_LOSS = 0.04f;
	private static final float OVER_LOSS = 0.10f;

	private final float bandLo, bandHi;
	private final float timeLimit;
	private float strength = 0.2f;
	private float breath = 1f;
	private boolean exhausted;
	private boolean spaceHeld, mouseHeld;
	private float progress;
	private float soundCd;
	private int milestone;

	public BlowScreen(OpenMinigamePayload p) {
		super(p);
		float d = difficultyClamped();
		float width = Ui.lerp(0.34f, 0.18f, d);
		this.bandLo = 0.5f - width / 2f;
		this.bandHi = 0.5f + width / 2f;
		this.timeLimit = Ui.lerp(34f, 24f, d);
	}

	@Override protected String goal() { return "火種に息を吹きかけて、火を育てる"; }

	@Override protected String[] help() {
		return new String[] { "スペース長押し：吹く（離すと弱まる／息が回復）", "強さを緑の帯に保つ。強すぎると火種が傷み、息切れすると吹けない" };
	}

	private boolean blowing() {
		return (spaceHeld || mouseHeld) && !exhausted && breath > 0f;
	}

	@Override
	protected void onKey(int key, boolean down) {
		if (key == GLFW.GLFW_KEY_SPACE) spaceHeld = down;
	}

	@Override
	protected void onMouseDown(double x, double y, int button) {
		if (button == 0) mouseHeld = true;
	}

	@Override
	protected void onMouseUp(double x, double y, int button) {
		if (button == 0) mouseHeld = false;
	}

	@Override
	protected void update(float dt) {
		boolean blow = blowing();
		if (blow) {
			strength += RISE * dt;
			breath -= BREATH_DRAIN * dt;
			if (breath <= 0f) {
				breath = 0f;
				exhausted = true;
				Ui.play(SoundEvents.GENERIC_BURN, 1.6f, 0.2f);
			}
			soundCd -= dt;
			if (soundCd <= 0f) {
				soundCd = 0.3f;
				Ui.play(SoundEvents.WOOL_HIT, 0.5f, 0.4f);
			}
			if (rng.nextFloat() < dt * 40f) {
				particle(panelX() + 40, top() + 84, 90f + rng.nextFloat() * 50f, (rng.nextFloat() - 0.5f) * 20f, 0f, 0.35f, 0xDDDDDD, 1f);
			}
		} else {
			strength -= FALL * dt;
			breath += BREATH_REGEN * dt;
			if (exhausted && breath >= BREATH_RESUME) exhausted = false;
			if (breath > 1f) breath = 1f;
		}
		strength = Ui.clamp(strength, 0f, 1f);
		float fullRate = 1f / FULL_SECONDS;
		if (strength >= bandLo && strength <= bandHi) {
			progress += fullRate * dt;
			if (rng.nextFloat() < dt * 12f) {
				particle(panelX() + 250 + (rng.nextFloat() - 0.5f) * 20f, top() + 90, (rng.nextFloat() - 0.5f) * 16f, -40f - rng.nextFloat() * 30f, 0f, 0.7f, 0xFFB030, 1f);
			}
		} else if (strength > 0.92f) {
			progress -= OVER_LOSS * dt;
			if (rng.nextFloat() < dt * 15f) {
				particle(panelX() + 250, top() + 85, (rng.nextFloat() - 0.5f) * 30f, -20f, -5f, 0.8f, 0x777777, 2f);
			}
		} else {
			progress -= OFF_BAND_LOSS * dt;
		}
		progress = Ui.clamp(progress, 0f, 1f);
		int ms = (int) (progress * 4f);
		if (ms > milestone) {
			milestone = ms;
			if (ms < 4) {
				Ui.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f + 0.2f * ms, 0.5f);
				flash(0xFFB040, 200);
			}
		}
		if (progress >= 1f) {
			end(true, 1f);
			return;
		}
		if (now() >= timeLimit) end(false, 0f);
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		int t = top(), x = gx();
		Ui.board(g, x, t, x + gw(), bottom());
		// 火の強さ（縦ゲージ）
		Ui.text(g, font, "火の強さ", x + 6, t + 3, Ui.PAPER);
		Ui.vband(g, x + 22, t + 16, 18, 86, bandLo, bandHi, strength);
		// 息ゲージ
		Ui.text(g, font, "息", x + 6, bottom() - 24, Ui.PAPER);
		Ui.progress(g, x + 22, bottom() - 22, 60, 8, breath, exhausted ? Ui.BAD : 0xFF6AB8E0);
		if (exhausted) Ui.text(g, font, "息切れ", x + 88, bottom() - 24, 0xFFFF8060);
		// 火種の鉢
		int cx = panelX() + 250, cy = t + 92;
		Ui.disc(g, cx, cy + 4, 28, 0xFF3A2A1A);
		g.fill(cx - 30, cy - 30, cx + 30, cy - 1, Ui.WOOD);
		Ui.disc(g, cx, cy + 2, 24, 0xFF1E1610);
		int glow = (int) (6 + 16 * progress);
		int c = progress < 0.33f ? 0xFF6A1A10 : (progress < 0.66f ? 0xFFC83A14 : 0xFFF08A20);
		Ui.disc(g, cx, cy + 2, glow, c);
		Ui.disc(g, cx, cy + 2, Math.max(2, glow / 2), 0xFFFFC860);
		// 炎（強さで高さが変わる）
		int fh = (int) (4 + 38 * strength * (0.3f + 0.7f * progress));
		for (int r = 0; r < fh; r += 2) {
			int hw = Math.max(1, (int) ((fh - r) * 0.28f + Math.sin(now() * 14 + r * 0.8) * 1.5));
			g.fill(cx - hw, cy - r - 4, cx + hw, cy - r - 2, r < fh / 2 ? 0xFFFFD040 : 0xFFE87020);
		}
		// 吹くときの口
		if (blowing()) Ui.text(g, font, "ふーっ", x + 54, t + 76, 0xFFFFFFFF);
		// 育ち
		Ui.progress(g, x + 100, bottom() - 22, 190, 8, progress, 0xFFE8802A);
		Ui.ctext(g, font, "火種の育ち " + Math.round(progress * 100) + "%", panelX() + 160, bottom() - 36, Ui.PAPER);
		int left = Math.max(0, (int) Math.ceil(timeLimit - now()));
		Ui.text(g, font, "残り" + left + "秒", panelX() + panelW() - 66, t + 3, left <= 5 ? 0xFFFF8060 : Ui.PAPER);
	}
}
