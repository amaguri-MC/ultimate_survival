package amaguri.ultimatesurvival.fire;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * 組んだ焚き火。状態 stage（laid/tinder/ember）と style（teepee/cabin）は契約（art がモデルを作る）。
 * 振る舞い（タイマー・形・ドロップ等）は fire 担当が書き足す。プロパティ名と値は変えない。
 */
public class FirePitBlock extends Block {
	public enum Stage implements StringRepresentable {
		LAID("laid"), TINDER("tinder"), EMBER("ember");
		private final String n;
		Stage(String n) { this.n = n; }
		@Override public String getSerializedName() { return n; }
	}

	public enum Style implements StringRepresentable {
		TEEPEE("teepee"), CABIN("cabin");
		private final String n;
		Style(String n) { this.n = n; }
		@Override public String getSerializedName() { return n; }
	}

	public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
	public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);
	public static final MapCodec<FirePitBlock> CODEC = simpleCodec(FirePitBlock::new);

	public static BlockBehaviour.Properties props() {
		return BlockBehaviour.Properties.of().strength(0.5f).sound(SoundType.WOOD).noOcclusion()
			.lightLevel(s -> s.getValue(STAGE) == Stage.EMBER ? 6 : 0);
	}

	public FirePitBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.LAID).setValue(STYLE, Style.TEEPEE));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE, STYLE);
	}
}
