package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** 重ねる：4つの材料をクリックした順に上から積む。正しい順は 砂利→砂→木炭→植物繊維。間違えたら失敗。 */
public final class LayerScreen extends GameBase {
	private static final String[] NAMES = { "砂利", "砂", "木炭", "植物繊維" };
	private static final int[] COLORS = { 0xFF8C8C92, 0xFFE3D08A, 0xFF2A2A2E, 0xFF7FA84A };
	private static final float POUR = 0.5f;
	private static final float WATER = 0.9f;

	private final int[] order = new int[4];
	private final int[] slots = { -1, -1, -1, -1 };
	private int placed;
	private float pour = -1f;
	private int pouringMat = -1;
	private boolean wrong;
	private float water = -1f;
	private final float timeLimit;

	public LayerScreen(OpenMinigamePayload p) {
		super(p);
		List<Integer> l = new ArrayList<>(List.of(0, 1, 2, 3));
		Collections.shuffle(l, new Random(p.session() * 31L + 7L));
		for (int i = 0; i < 4; i++) order[i] = l.get(i);
		this.timeLimit = Ui.lerp(45f, 25f, difficultyClamped());
	}

	private int btnX() { return gx() + 8; }
	private int btnY(int i) { return top() + 6 + i * 31; }
	private int jarX() { return panelX() + 200; }
	private int slotY(int i) { return top() + 22 + i * 27; }

	@Override protected String goal() { return "ろ過器に材料を上から順に入れる"; }

	@Override protected String[] help() {
		return new String[] { "材料をクリック（1〜4キー）して上の層から積む", "水は上から下へ流れる。大きいゴミから順に取り、最後は布代わりの繊維で受ける" };
	}

	private void pick(int mat) {
		if (pour >= 0f || water >= 0f || wrong || ended()) return;
		for (int i = 0; i < placed; i++) if (slots[i] == mat) return;
		slots[placed] = mat;
		pouringMat = mat;
		pour = 0f;
		Ui.play(mat == 0 ? SoundEvents.GRAVEL_PLACE : (mat == 1 ? SoundEvents.SAND_PLACE : (mat == 2 ? SoundEvents.STONE_PLACE : SoundEvents.WOOL_PLACE)), 1f, 0.7f);
		if (mat != placed) {
			wrong = true;
			shake(3f, 300);
			Ui.play(SoundEvents.VILLAGER_NO, 1.0f, 0.5f);
		}
	}

	@Override
	protected void onKey(int key, boolean down) {
		if (!down) return;
		int i = key - GLFW.GLFW_KEY_1;
		if (i >= 0 && i < 4) pick(order[i]);
	}

	@Override
	protected void onMouseDown(double x, double y, int button) {
		if (button != 0) return;
		for (int i = 0; i < 4; i++) {
			if (inside(x, y, btnX(), btnY(i), btnX() + 130, btnY(i) + 26)) {
				pick(order[i]);
				return;
			}
		}
	}

	@Override
	protected void update(float dt) {
		if (pour >= 0f) {
			pour += dt;
			if (pour >= POUR) {
				pour = -1f;
				placed++;
				int jx = jarX() + 5;
				for (int i = 0; i < 6; i++) particle(jx + 40 + rng.nextFloat() * 30f, slotY(placed - 1) + 14, (rng.nextFloat() - 0.5f) * 40f, -20f, 120f, 0.35f, COLORS[pouringMat] & 0xFFFFFF, 2f);
				if (wrong) {
					end(false, 0f);
				} else if (placed >= 4) {
					water = 0f;
				}
			}
		}
		if (water >= 0f) {
			water += dt;
			if (rng.nextFloat() < dt * 60f) {
				float f = Math.min(1f, water / WATER);
				particle(jarX() + 15 + rng.nextFloat() * 60f, slotY(0) + f * 108f, 0f, 30f, 60f, 0.3f, 0x4A9AE0, 2f);
			}
			if (water >= WATER) {
				water = -1f;
				Ui.play(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1f, 0.6f);
				end(true, 1f);
			}
		}
		if (!ended() && water < 0f && pour < 0f && now() >= timeLimit) end(false, 0f);
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		int x = gx(), t = top();
		Ui.board(g, x, t, x + gw(), bottom());
		for (int i = 0; i < 4; i++) {
			int mat = order[i];
			int bx = btnX(), by = btnY(i);
			boolean used = false;
			int n = placed + (pour >= 0f ? 1 : 0);
			for (int s = 0; s < n && s < 4; s++) if (slots[s] == mat) used = true;
			boolean hover = !used && inside(mx, my, bx, by, bx + 130, by + 26);
			Ui.rect(g, bx, by, bx + 130, by + 26, used ? 0xFF6A5236 : (hover ? 0xFFD8B070 : 0xFFC09A62), Ui.LINE);
			g.fill(bx + 4, by + 4, bx + 22, by + 22, Ui.LINE);
			g.fill(bx + 5, by + 5, bx + 21, by + 21, COLORS[mat]);
			Ui.text(g, font, (i + 1) + "  " + NAMES[mat], bx + 28, by + 9, used ? 0xFF9A8A70 : Ui.PAPER);
		}
		// ろ過器（上から 1〜4 層）
		int jx = jarX();
		g.fill(jx - 3, slotY(0) - 6, jx + 93, slotY(3) + 30, Ui.LINE);
		g.fill(jx, slotY(0) - 6, jx + 90, slotY(3) + 27, 0xFF52463A);
		Ui.ctext(g, font, "ろ過器", jx + 45, slotY(0) - 19, Ui.PAPER);
		for (int i = 0; i < 4; i++) {
			int sy = slotY(i);
			g.fill(jx + 3, sy, jx + 87, sy + 26, 0xFF3A2E24);
			if (i < placed) {
				g.fill(jx + 3, sy, jx + 87, sy + 26, COLORS[slots[i]]);
				g.fill(jx + 3, sy, jx + 87, sy + 2, 0x40FFFFFF);
				Ui.ctext(g, font, NAMES[slots[i]], jx + 45, sy + 9, 0xFFF8F0E0);
			} else if (i == placed && pour >= 0f) {
				float k = Math.min(1f, pour / POUR);
				int dy = Math.round((1f - k) * -30f);
				g.fill(jx + 3, sy + dy, jx + 87, sy + 26 + dy, COLORS[slots[i]]);
				Ui.ctext(g, font, NAMES[slots[i]], jx + 45, sy + 9 + dy, 0xFFF8F0E0);
			} else {
				Ui.ctext(g, font, (i + 1) + "層目", jx + 45, sy + 9, 0xFF7A6A58);
			}
		}
		if (wrong && pour < 0f) g.fill(jx + 3, slotY(placed - 1), jx + 87, slotY(placed - 1) + 26, 0x80D03020);
		if (water >= 0f) {
			int wy = slotY(0) - 6 + Math.round(Math.min(1f, water / WATER) * 108f);
			g.fill(jx + 3, slotY(0) - 6, jx + 87, wy, 0x604A9AE0);
		}
		int left = Math.max(0, (int) Math.ceil(timeLimit - now()));
		Ui.text(g, font, "残り" + left + "秒", x + 8, bottom() - 12, left <= 5 ? 0xFFFF8060 : Ui.PAPER);
	}
}
