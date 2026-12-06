package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 打ち欠き：5x5 の石から外側のマスを叩いて欠き、見本の形（斧頭）にする。 */
public final class KnapScreen extends GameBase {
	/** 残すマス（斧頭）。extra=0。 */
	private static final String[] SHAPE_AXE = {
		".##..",
		"####.",
		"#####",
		"####.",
		".##..",
	};
	private static final int N = 5;
	private static final int CELL = 26;
	private static final int HITS_TO_BREAK = 2;

	private final boolean[][] keep = new boolean[N][N];
	private final boolean[][] removed = new boolean[N][N];
	private final int[] hits = new int[N * N];
	private final float timeLimit;
	private float t = 0f;
	private int bad = -1; // 叩いてしまった「残すマス」
	private int removeLeft = 0;

	public KnapScreen(OpenMinigamePayload p) {
		super(p);
		String[] shape = SHAPE_AXE;
		for (int r = 0; r < N; r++) {
			for (int c = 0; c < N; c++) {
				keep[r][c] = shape[r].charAt(c) == '#';
				if (!keep[r][c]) removeLeft++;
			}
		}
		this.timeLimit = Ui.lerp(50f, 26f, d);
	}

	@Override
	protected String help() {
		return "石の外側のマスをクリックして欠く（2回で割れる）\n赤い見本の形を残す。残すマスを叩くと割れて失敗";
	}

	private int gridX() { return panelX() + 22; }

	private int gridY() { return panelY() + 36; }

	private boolean exposed(int r, int c) {
		if (r == 0 || c == 0 || r == N - 1 || c == N - 1) return true;
		return removed[r - 1][c] || removed[r + 1][c] || removed[r][c - 1] || removed[r][c + 1];
	}

	@Override
	protected void update(float dt, int mx, int my) {
		t += dt;
		if (t >= timeLimit) {
			toast("時間切れ…", Ui.RED, 800);
			lose();
		}
	}

	@Override
	protected void onClick(int mx, int my, int button) {
		int c = Math.floorDiv(mx - gridX(), CELL);
		int r = Math.floorDiv(my - gridY(), CELL);
		if (r < 0 || c < 0 || r >= N || c >= N || removed[r][c]) return;
		float cx = gridX() + c * CELL + CELL / 2f, cy = gridY() + r * CELL + CELL / 2f;
		if (keep[r][c]) {
			bad = r * N + c;
			burst(cx, cy, Ui.STONE_LIGHT, 24);
			Ui.play(SoundEvents.STONE_BREAK, 0.7f, 0.9f);
			toast("残すマスが割れた！", Ui.RED, 1200);
			shake(4, 300);
			lose();
			return;
		}
		if (!exposed(r, c)) {
			Ui.play(SoundEvents.STONE_HIT, 0.5f, 0.5f);
			toast("外側から欠こう", Ui.YELLOW, 700);
			return;
		}
		int i = r * N + c;
		hits[i]++;
		if (hits[i] < HITS_TO_BREAK) {
			Ui.play(SoundEvents.STONE_HIT, 1.0f + rng.nextFloat() * 0.2f, 0.7f);
			burst(cx, cy, Ui.STONE_DARK, 4);
			shake(1, 120);
		} else {
			removed[r][c] = true;
			removeLeft--;
			Ui.play(SoundEvents.STONE_BREAK, 1.3f, 0.6f);
			burst(cx, cy, Ui.STONE_LIGHT, 14);
			flash(0x22FFFFFF, 120);
			shake(2, 160);
			if (removeLeft <= 0) win(Ui.clamp(1f - t / timeLimit, 0f, 1f));
		}
	}

	@Override
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		drawTimeBar(g, x, y, w, 1f - t / timeLimit);
		int gx = gridX(), gy = gridY();
		g.fill(gx - 3, gy - 3, gx + N * CELL + 3, gy + N * CELL + 3, Ui.INK);
		g.fill(gx - 2, gy - 2, gx + N * CELL + 2, gy + N * CELL + 2, Ui.SOIL_DARK);
		int hc = Math.floorDiv(mx - gx, CELL), hr = Math.floorDiv(my - gy, CELL);
		for (int r = 0; r < N; r++) {
			for (int c = 0; c < N; c++) {
				int px = gx + c * CELL, py = gy + r * CELL;
				if (removed[r][c]) {
					g.fill(px, py, px + CELL, py + CELL, 0xFF3A2A18);
					continue;
				}
				int shade = ((r * 7 + c * 13) % 5) * 4;
				int base = 0xFF000000 | ((0x7C + shade) << 16) | ((0x7A + shade) << 8) | (0x75 + shade);
				g.fill(px + 1, py + 1, px + CELL - 1, py + CELL - 1, base);
				g.fill(px + 1, py + 1, px + CELL - 1, py + 3, Ui.STONE_LIGHT);
				g.fill(px + 1, py + CELL - 3, px + CELL - 1, py + CELL - 1, Ui.STONE_DARK);
				if (hits[r * N + c] > 0) {
					Ui.line(g, px + 5, py + 4, px + CELL / 2, py + CELL / 2, 2, Ui.INK);
					Ui.line(g, px + CELL / 2, py + CELL / 2, px + CELL - 6, py + CELL - 4, 2, Ui.INK);
					Ui.line(g, px + CELL / 2, py + CELL / 2, px + CELL - 5, py + 6, 1, Ui.INK);
				}
				if (keep[r][c] && d < 0.5f) {
					g.fill(px + CELL / 2 - 2, py + CELL / 2 - 2, px + CELL / 2 + 2, py + CELL / 2 + 2, Ui.RED);
				}
				if (bad == r * N + c) {
					g.fill(px, py, px + CELL, py + CELL, 0xAAC4452F);
				}
			}
		}
		if (playing() && hr >= 0 && hc >= 0 && hr < N && hc < N && !removed[hr][hc]) {
			g.outline(gx + hc * CELL, gy + hr * CELL, CELL, CELL, exposed(hr, hc) ? 0xFFFFF2D0 : 0xFF6A5A48);
		}

		// 見本
		int sx = x + w - 112, sy = y + 52, sc = 14;
		Ui.centered(g, font, "見本（残す形）", sx + N * sc / 2, y + 36, Ui.PAPER);
		g.fill(sx - 3, sy - 3, sx + N * sc + 3, sy + N * sc + 3, Ui.INK);
		g.fill(sx - 2, sy - 2, sx + N * sc + 2, sy + N * sc + 2, Ui.SOIL_DARK);
		for (int r = 0; r < N; r++) {
			for (int c = 0; c < N; c++) {
				if (keep[r][c]) g.fill(sx + c * sc + 1, sy + r * sc + 1, sx + c * sc + sc - 1, sy + r * sc + sc - 1, Ui.RED);
			}
		}
		Ui.centered(g, font, "残り " + removeLeft + " マス", sx + N * sc / 2, sy + N * sc + 8, Ui.PAPER);
		if (d < 0.5f) Ui.centered(g, font, "赤い点＝残す", sx + N * sc / 2, sy + N * sc + 20, Ui.WOOD_LIGHT);
	}
}
