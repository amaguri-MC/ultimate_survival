package amaguri.ultimatesurvival.gamesa;

import amaguri.ultimatesurvival.gamesa.util.GameBase;
import amaguri.ultimatesurvival.gamesa.util.Ui;
import amaguri.ultimatesurvival.net.OpenMinigamePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;

/** 縛る：表示される矢印8個を制限時間内に順に入力。間違い3回で失敗。 */
public final class LashScreen extends GameBase {
	private static final int COUNT = 8;
	private static final int MAX_MISS = 3;
	private static final int SLOT = 34;

	private final int[] seq = new int[COUNT]; // 0=上 1=下 2=左 3=右
	private final float timeLimit = Ui.lerp(15f, 8f, d);
	private float t = 0f;
	private int pos = 0;
	private int miss = 0;
	private long wrongAt = 0;

	public LashScreen(OpenMinigamePayload p) {
		super(p);
		for (int i = 0; i < COUNT; i++) {
			int v = rng.nextInt(4);
			if (i > 0 && v == seq[i - 1] && rng.nextInt(3) != 0) v = rng.nextInt(4);
			seq[i] = v;
		}
	}

	@Override
	protected String help() {
		return "矢印キー（または WASD）で、表示の順に入力\n間違いは3回まで。時間内に8個そろえる";
	}

	private static int dirOf(int key) {
		return switch (key) {
			case KEY_UP, KEY_W -> 0;
			case KEY_DOWN, KEY_S -> 1;
			case KEY_LEFT, KEY_A -> 2;
			case KEY_RIGHT, KEY_D -> 3;
			default -> -1;
		};
	}

	@Override
	protected void onKey(int key) {
		int dir = dirOf(key);
		if (dir < 0 || pos >= COUNT) return;
		if (dir == seq[pos]) {
			pos++;
			Ui.play(SoundEvents.LEVER_CLICK, 0.9f + pos * 0.06f, 0.5f);
			Ui.play(SoundEvents.WOOL_HIT, 1.2f, 0.4f);
			int cx = slotX(pos - 1) + SLOT / 2;
			burst(cx, panelY() + 92, 0xFFC8B070, 6);
			if (pos >= COUNT) win(Ui.clamp(1f - t / timeLimit, 0f, 1f));
		} else {
			miss++;
			wrongAt = System.currentTimeMillis();
			Ui.play(SoundEvents.ANVIL_LAND, 1.4f, 0.3f);
			shake(3, 220);
			flash(0x44C04030, 200);
			if (miss >= MAX_MISS) {
				toast("間違いすぎ…", Ui.RED, 1000);
				lose();
			}
		}
	}

	private int slotX(int i) {
		return panelX() + (panelW() - COUNT * SLOT) / 2 + i * SLOT;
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
	protected void draw(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		drawTimeBar(g, x, y, w, 1f - t / timeLimit);
		Ui.centered(g, font, "入力 " + pos + " / " + COUNT, x + w / 2, y + 40, Ui.PAPER);
		boolean wrong = System.currentTimeMillis() - wrongAt < 250;
		for (int i = 0; i < COUNT; i++) {
			int sx = slotX(i), sy = y + 62;
			boolean done = i < pos, cur = i == pos;
			int fill = done ? 0xFF3F5A2C : (cur ? Ui.SOIL_LIGHT : Ui.SOIL);
			Ui.box(g, sx + 2, sy, SLOT - 4, 60, fill, cur ? (wrong ? Ui.RED : 0xFFFFF2D0) : Ui.INK);
			int col = done ? 0xFF8FCB6A : (cur ? Ui.INK : Ui.SOIL_DARK);
			if (cur && wrong) col = Ui.RED;
			Ui.arrow(g, sx + SLOT / 2, sy + 30, 11, seq[i], col);
			if (cur) g.fill(sx + SLOT / 2 - 3, sy + 66, sx + SLOT / 2 + 3, sy + 70, Ui.YELLOW);
		}
		// 間違いの数
		g.text(font, "ミス", x + 24, y + 140, Ui.PAPER);
		for (int i = 0; i < MAX_MISS; i++) {
			int bx = x + 54 + i * 18;
			Ui.box(g, bx, y + 138, 14, 12, i < miss ? Ui.RED : Ui.SOIL_DARK, Ui.INK);
			if (i < miss) g.centeredText(font, "×", bx + 7, y + 140, 0xFFFFF2D0);
		}
		// 紐が巻かれていく絵
		int rx = x + w - 120, ry = y + 140;
		g.fill(rx, ry, rx + 96, ry + 12, Ui.WOOD);
		int wraps = pos;
		for (int i = 0; i < wraps; i++) {
			g.fill(rx + 6 + i * 11, ry - 2, rx + 9 + i * 11, ry + 14, 0xFFE8D8A0);
			g.fill(rx + 9 + i * 11, ry - 2, rx + 11 + i * 11, ry + 14, 0xFF8A7440);
		}
	}
}
