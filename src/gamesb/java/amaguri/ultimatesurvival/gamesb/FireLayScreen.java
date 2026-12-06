package amaguri.ultimatesurvival.gamesb;

import amaguri.ultimatesurvival.gamesb.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/**
 * 薪組み：型（ティピー／井桁）を選び、見下ろしの盤面に 焚き付け2本→薪3本 をドラッグして置く。
 * 置き場所がずれると崩れて置き直し。崩れ3回で失敗。score：ティピー=0、井桁=1。
 */
public final class FireLayScreen extends GameBase {
	private static final int PIECES = 5;
	private static final int MAX_COLLAPSE = 3;
	private static final int BOARD = 150;
	private static final float FALL_SECONDS = 0.5f;

	private static final String[] PIECE_NAME = { "焚き付け1", "焚き付け2", "薪1", "薪2", "薪3" };
	private static final int[] LEN = { 38, 38, 50, 50, 50 };
	private static final int[] THICK = { 5, 5, 9, 9, 9 };
	private static final int[] COLOR = { 0xFFD2B070, 0xFFD2B070, 0xFF7A4E2A, 0xFF7A4E2A, 0xFF7A4E2A };
	/** ティピー：中心から見た角度（度）。軸は中心向き、中心からの距離 30。 */
	private static final int[] TEEPEE_ANGLE = { 90, 270, 0, 150, 210 };
	private static final float TEEPEE_R = 30f;
	/** 井桁：x, y, 軸の角度（度）。焚き付け2本を横、薪2本を縦、最後の薪を横。 */
	private static final int[][] CABIN = { { 0, -20, 0 }, { 0, 20, 0 }, { -22, 0, 90 }, { 22, 0, 90 }, { 0, 0, 0 } };

	private final float tol;
	private int style = -1; // 0=ティピー 1=井桁
	private int placed;
	private int collapses;
	private boolean dragging;
	private double dragX, dragY;
	private float fallT = -1f;
	private float fallX, fallY;
	private double fallAng;
	private String msg = "";
	private float msgT;

	public FireLayScreen(OpenMinigamePayload p) {
		super(p);
		this.tol = Ui.lerp(13f, 7f, difficultyClamped());
	}

	@Override protected int panelH() { return 230; }

	private int bcx() { return panelX() + 89; }
	private int bcy() { return top() + 80; }
	private int trayX() { return panelX() + 255; }
	private int trayY() { return top() + 120; }
	private int boxX(int i) { return gx() + i * 166; }

	@Override protected String goal() {
		return style < 0 ? "焚き火の組み方（型）を選ぶ" : (style == 0 ? "ティピー型：焚き付け2本→薪3本を立てかける" : "井桁型：焚き付け2本→薪3本を交互に重ねる");
	}

	@Override protected String[] help() {
		if (style < 0) return new String[] { "クリック（または 1 / 2 キー）で型を選ぶ", "ティピーはつきやすいが早く燃え尽きる。井桁は長持ちだがつきにくい" };
		return new String[] { "右の材料を盤面の薄い目安の位置までドラッグして離す", "ずれると崩れて置き直し。崩れが3回で失敗" };
	}

	// ---- 目安の位置 ----
	private float targetX(int i) {
		return style == 0 ? bcx() + (float) Math.cos(Math.toRadians(TEEPEE_ANGLE[i])) * TEEPEE_R : bcx() + CABIN[i][0];
	}

	private float targetY(int i) {
		return style == 0 ? bcy() + (float) Math.sin(Math.toRadians(TEEPEE_ANGLE[i])) * TEEPEE_R : bcy() + CABIN[i][1];
	}

	private double targetAngle(int i) {
		return Math.toRadians(style == 0 ? TEEPEE_ANGLE[i] : CABIN[i][2]);
	}

	private double dragAngle(int i) {
		if (style == 0) return Math.atan2(dragY - bcy(), dragX - bcx());
		return targetAngle(i);
	}

	// ---- 入力 ----
	private void choose(int s) {
		style = s;
		Ui.play(SoundEvents.WOOD_PLACE, 1f, 0.7f);
		flash(0xC89050, 150);
	}

	@Override
	protected void onKey(int key, boolean down) {
		if (!down || style >= 0) return;
		if (key == GLFW.GLFW_KEY_1) choose(0);
		else if (key == GLFW.GLFW_KEY_2) choose(1);
	}

	@Override
	protected void onMouseDown(double x, double y, int button) {
		if (button != 0) return;
		if (style < 0) {
			for (int i = 0; i < 2; i++) {
				if (inside(x, y, boxX(i), top() + 6, boxX(i) + 154, top() + 140)) {
					choose(i);
					return;
				}
			}
			return;
		}
		if (fallT >= 0f || placed >= PIECES) return;
		int hl = Math.max(LEN[placed] / 2, 14);
		if (inside(x, y, trayX() - hl - 4, trayY() - 14, trayX() + hl + 4, trayY() + 14)) {
			dragging = true;
			dragX = x;
			dragY = y;
			Ui.play(SoundEvents.WOOD_STEP, 1.2f, 0.5f);
		}
	}

	@Override
	protected void onMouseDrag(double x, double y) {
		if (dragging) {
			dragX = x;
			dragY = y;
		}
	}

	@Override
	protected void onMouseUp(double x, double y, int button) {
		if (!dragging || button != 0) return;
		dragging = false;
		dragX = x;
		dragY = y;
		int half = BOARD / 2;
		boolean onBoard = inside(x, y, bcx() - half, bcy() - half, bcx() + half, bcy() + half);
		if (!onBoard) {
			msg = "盤面の上で離す";
			msgT = 1f;
			return;
		}
		float dx = (float) x - targetX(placed), dy = (float) y - targetY(placed);
		if (Math.sqrt(dx * dx + dy * dy) <= tol) {
			Ui.play(SoundEvents.WOOD_PLACE, 0.9f + 0.05f * placed, 0.9f);
			for (int i = 0; i < 5; i++) particle(targetX(placed), targetY(placed), (rng.nextFloat() - 0.5f) * 40f, (rng.nextFloat() - 0.5f) * 40f, 40f, 0.4f, 0xC8A878, 1f);
			placed++;
			msg = "ぴたり！";
			msgT = 0.6f;
			if (placed >= PIECES) end(true, style == 1 ? 1f : 0f);
		} else {
			collapses++;
			Ui.play(SoundEvents.WOOD_BREAK, 0.8f, 0.8f);
			Ui.play(SoundEvents.GRAVEL_HIT, 0.7f, 0.6f);
			shake(3f, 350);
			flash(0xD05030, 250);
			fallT = 0f;
			fallX = (float) x;
			fallY = (float) y;
			fallAng = dragAngle(placed);
			for (int i = 0; i < 10; i++) particle((float) x, (float) y, (rng.nextFloat() - 0.5f) * 110f, -60f * rng.nextFloat(), 220f, 0.6f, 0x9A7040, 2f);
			msg = "崩れた！置き直し";
			msgT = 1f;
			if (collapses >= MAX_COLLAPSE) end(false, 0f);
		}
	}

	@Override
	protected void update(float dt) {
		if (fallT >= 0f) {
			fallT += dt;
			if (fallT >= FALL_SECONDS) fallT = -1f;
		}
		if (msgT > 0f) msgT -= dt;
	}

	// ---- 描画 ----
	private void drawPiece(GuiGraphicsExtractor g, float x, float y, double ang, int i, boolean outline) {
		if (outline) Ui.bar(g, x, y, ang, LEN[i], THICK[i] + 2, Ui.LINE);
		Ui.bar(g, x, y, ang, LEN[i], THICK[i], COLOR[i]);
		// 木口
		double c = Math.cos(ang), s = Math.sin(ang);
		int ex = Math.round((float) (x + c * LEN[i] / 2)), ey = Math.round((float) (y + s * LEN[i] / 2));
		int h = Math.max(1, THICK[i] / 2 - 1);
		g.fill(ex - h, ey - h, ex + h, ey + h, i < 2 ? 0xFFE8D4A0 : 0xFFA8794A);
	}

	private void drawChoice(GuiGraphicsExtractor g, int mx, int my) {
		String[] title = { "ティピー型", "井桁型" };
		String[][] desc = { { "つきやすい", "早く燃え尽きる" }, { "長持ち", "つきにくい" } };
		String[] how = { "中心に立てかける", "交互に直角に重ねる" };
		for (int i = 0; i < 2; i++) {
			int x0 = boxX(i), y0 = top() + 6, x1 = x0 + 154, y1 = top() + 140;
			boolean hover = inside(mx, my, x0, y0, x1, y1);
			Ui.rect(g, x0, y0, x1, y1, hover ? 0xFFC9A468 : 0xFFB08A58, Ui.LINE);
			int cx = x0 + 77, cy = y0 + 42;
			g.fill(cx - 36, cy - 36, cx + 36, cy + 36, 0xFF6A5236);
			if (i == 0) {
				for (int k = 0; k < 5; k++) {
					double a = Math.toRadians(TEEPEE_ANGLE[k]);
					Ui.bar(g, cx + (float) Math.cos(a) * 14f, cy + (float) Math.sin(a) * 14f, a, 26, k < 2 ? 4 : 6, COLOR[k]);
				}
			} else {
				for (int k = 0; k < 5; k++) {
					Ui.bar(g, cx + CABIN[k][0] * 0.6f, cy + CABIN[k][1] * 0.6f, Math.toRadians(CABIN[k][2]), 28, k < 2 ? 4 : 6, COLOR[k]);
				}
			}
			Ui.ctext(g, font, (i + 1) + "  " + title[i], cx, y0 + 84, Ui.PAPER);
			g.centeredText(font, desc[i][0], cx, y0 + 98, 0xFF2A1A0A);
			g.centeredText(font, desc[i][1], cx, y0 + 109, 0xFF2A1A0A);
			g.centeredText(font, how[i], cx, y0 + 122, 0xFF4A2E18);
		}
	}

	private void drawPlace(GuiGraphicsExtractor g, int mx, int my) {
		int half = BOARD / 2;
		int bx = bcx(), by = bcy();
		// 見下ろしの地面
		Ui.rect(g, bx - half, by - half, bx + half, by + half, 0xFF6A5236, Ui.LINE);
		Ui.ring(g, bx, by, 68, 48, 0xFF8A8A90);
		Ui.text(g, font, "見下ろし", bx - half + 3, by - half + 3, 0xFFD8CFC0);
		// 目安（薄く）
		for (int i = placed; i < PIECES; i++) {
			int a = i == placed ? 120 : 45;
			Ui.bar(g, targetX(i), targetY(i), targetAngle(i), LEN[i], 2, Ui.argb(a, 0xFFF2D0));
		}
		if (placed < PIECES) Ui.ring(g, Math.round(targetX(placed)), Math.round(targetY(placed)), Math.round(tol), 20, Ui.argb(90, 0xFFF2D0));
		// 置いた物
		for (int i = 0; i < placed; i++) drawPiece(g, targetX(i), targetY(i), targetAngle(i), i, true);
		// 崩れる演出
		if (fallT >= 0f) {
			float k = fallT / FALL_SECONDS;
			drawPiece(g, fallX + k * 14f, fallY + k * 40f, fallAng + k * 3.0, placed, false);
		}
		// 右：材料の一覧
		int lx = panelX() + 182;
		Ui.text(g, font, "置く順番", lx, top() + 4, Ui.PAPER);
		for (int i = 0; i < PIECES; i++) {
			int y = top() + 18 + i * 13;
			String mark = i < placed ? "済" : (i == placed ? "▶" : "・");
			int col = i < placed ? 0xFF9ADA70 : (i == placed ? 0xFFFFE070 : 0xFFB8A888);
			Ui.text(g, font, mark + " " + PIECE_NAME[i], lx, y, col);
		}
		// 材料置き場
		int tx = trayX(), ty = trayY();
		g.fill(tx - 62, ty - 20, tx + 62, ty + 20, 0xFF52463A);
		g.fill(tx - 61, ty - 19, tx + 61, ty + 19, 0xFF6A5236);
		if (placed < PIECES && !dragging) drawPiece(g, tx, ty, 0.0, placed, true);
		if (placed < PIECES) g.centeredText(font, "ここからドラッグ", tx, ty + 24, 0xFFD8CFC0);
		// 崩れの数
		Ui.text(g, font, "崩れ", lx, top() + 150, Ui.PAPER);
		for (int i = 0; i < MAX_COLLAPSE; i++) {
			int dx = lx + 30 + i * 12;
			Ui.rect(g, dx, top() + 151, dx + 8, top() + 159, i < collapses ? Ui.BAD : 0xFF3A2A1A, Ui.LINE);
		}
		if (dragging && placed < PIECES) {
			drawPiece(g, (float) dragX, (float) dragY, dragAngle(placed), placed, true);
		}
		if (msgT > 0f) Ui.ctext(g, font, msg, bx, by + half + 6, 0xFFFFE070);
	}

	@Override
	protected void drawGame(GuiGraphicsExtractor g, int mx, int my) {
		if (style < 0) drawChoice(g, mx, my);
		else drawPlace(g, mx, my);
	}
}
