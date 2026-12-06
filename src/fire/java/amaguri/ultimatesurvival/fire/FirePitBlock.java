package amaguri.ultimatesurvival.fire;

import amaguri.ultimatesurvival.UsItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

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
	/** 低い当たり判定（組んだ薪の山）。 */
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 4, 15);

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

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	/** 壊したら置いた材料の一部を返す（プレイヤーが壊したとき）。 */
	@Override
	protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
		super.spawnAfterBreak(state, level, pos, tool, dropExperience);
		Block.popResource(level, pos, new ItemStack(UsItems.FIREWOOD, FireLogic.REFUND_FIREWOOD));
		Block.popResource(level, pos, new ItemStack(UsItems.KINDLING, FireLogic.REFUND_KINDLING));
	}

	/**
	 * 火種を置く：stage=ember にして期限を保存し、tick を予約する。
	 * 期限は FireData に持つので、段階が変わった後の古い予約が来ても誤って戻さない（tick() が期限を見直す）。
	 */
	public static void setEmber(ServerLevel level, BlockPos pos, BlockState state) {
		FireData.get(level).setEmberExpiry(pos, FireLogic.emberExpiry(level.getGameTime()));
		level.setBlock(pos, state.setValue(STAGE, Stage.EMBER), 3);
		level.scheduleTick(pos, state.getBlock(), amaguri.ultimatesurvival.UsConfig.EMBER_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		FireData data = FireData.get(level);
		if (state.getValue(STAGE) != Stage.EMBER) {
			data.removeEmber(pos);
			return;
		}
		long remain = FireLogic.emberRemaining(level.getGameTime(), data.getEmberExpiry(pos));
		if (remain > 0) {
			// 古い予約が先に来た：まだ期限前なので残りぶんだけ再予約
			level.scheduleTick(pos, this, (int) Math.min(remain, Integer.MAX_VALUE));
			return;
		}
		data.removeEmber(pos);
		level.setBlock(pos, state.setValue(STAGE, Stage.LAID), 3);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
		level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 1.4f);
	}
}
