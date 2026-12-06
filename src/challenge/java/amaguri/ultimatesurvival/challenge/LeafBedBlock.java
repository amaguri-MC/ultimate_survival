package amaguri.ultimatesurvival.challenge;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 寝床（草と葉を敷いた低い寝床）。振る舞いは challenge 担当が書き足す。状態は持たない（art は単一モデル）。 */
public class LeafBedBlock extends Block {
	public static final MapCodec<LeafBedBlock> CODEC = simpleCodec(LeafBedBlock::new);

	public static BlockBehaviour.Properties props() {
		return BlockBehaviour.Properties.of().strength(0.3f).sound(SoundType.GRASS).noOcclusion();
	}

	public LeafBedBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}
}
