package com.github.yimeng261.maidspell.client.model;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.block.MaidSpellBlocks;
import com.mojang.math.Quadrant;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 黑框无缝玻璃：相邻的玻璃之间不画边框，只在连片的外沿留一圈。
 * <p>
 * 在世界里按邻居现算各面该画哪几段边框；物品与粒子不带世界信息，沿用原模型的整框贴图。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class BlackFramedGlassModel extends DelegateBlockStateModel {
    private static final Direction[] FACES = Direction.values();
    private static final int EDGE_COUNT = 4;
    private static final int CORNER_COUNT = 4;

    // 贴图坐标：四条边从顶边起顺时针排列，每个角紧跟在它所在的边之后。
    private static final Rect[] FRAME_PARTS = {
        new Rect(1, 0, 15, 1), new Rect(15, 1, 16, 15),
        new Rect(1, 15, 15, 16), new Rect(0, 1, 1, 15),
        new Rect(15, 0, 16, 1), new Rect(15, 15, 16, 16),
        new Rect(0, 15, 1, 16), new Rect(0, 0, 1, 1)
    };
    /** 只烘焙几十个面，不值得去重 */
    private static final ModelBaker.Interner NO_INTERNING = new ModelBaker.Interner() {
        @Override
        public Vector3fc vector(Vector3fc vector) {
            return vector;
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
            return material;
        }
    };

    private final Map<Direction, List<List<BakedQuad>>> quadsByFace = new EnumMap<>(Direction.class);
    /** 原模型的第一个部件，边框部件的环境光遮蔽、粒子贴图与材质标记都跟它走 */
    @Nullable
    private final BlockStateModelPart template;

    private BlackFramedGlassModel(BlockStateModel original) {
        super(original);
        List<BlockStateModelPart> originalParts = new ArrayList<>();
        original.collectParts(RandomSource.create(0L), originalParts);
        this.template = originalParts.isEmpty() ? null : originalParts.getFirst();
        BakedQuad.MaterialInfo material = template == null ? null : sampleMaterial(template);
        if (material == null) {
            return;
        }
        for (Direction face : FACES) {
            FaceAxes axes = FaceAxes.forFace(face);
            List<BakedQuad> parts = new ArrayList<>(FRAME_PARTS.length);
            for (Rect rect : FRAME_PARTS) {
                parts.add(rect.bake(material, face, axes));
            }

            List<List<BakedQuad>> variants = new ArrayList<>(1 << FRAME_PARTS.length);
            for (int mask = 0; mask < 1 << FRAME_PARTS.length; mask++) {
                List<BakedQuad> quads = new ArrayList<>(FRAME_PARTS.length);
                for (int part = 0; part < FRAME_PARTS.length; part++) {
                    if ((mask & (1 << part)) != 0) {
                        quads.add(parts.get(part));
                    }
                }
                variants.add(List.copyOf(quads));
            }
            quadsByFace.put(face, List.copyOf(variants));
        }
    }

    @Nullable
    private static BakedQuad.MaterialInfo sampleMaterial(BlockStateModelPart part) {
        for (Direction face : FACES) {
            List<BakedQuad> quads = part.getQuads(face);
            if (!quads.isEmpty()) {
                return quads.getFirst().materialInfo();
            }
        }
        List<BakedQuad> unculled = part.getQuads(null);
        return unculled.isEmpty() ? null : unculled.getFirst().materialInfo();
    }

    @SubscribeEvent
    public static void onModelBake(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().computeIfPresent(
            MaidSpellBlocks.BLACK_FRAMED_GLASS.get().defaultBlockState(),
            (state, original) -> new BlackFramedGlassModel(original));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
                             List<BlockStateModelPart> parts) {
        if (template == null || quadsByFace.isEmpty()) {
            super.collectParts(level, pos, state, random, parts);
            return;
        }
        Block glass = state.getBlock();
        int[] masks = new int[FACES.length];
        for (Direction face : FACES) {
            if (!level.getBlockState(pos.relative(face)).is(glass)) {
                masks[face.ordinal()] = frameMask(level, pos, glass, face);
            }
        }
        parts.add(new FramePart(masks));
    }

    private static int frameMask(BlockAndTintGetter level, BlockPos pos, Block glass, Direction face) {
        FaceAxes axes = FaceAxes.forFace(face);
        int mask = 0;
        for (int edge = 0; edge < EDGE_COUNT; edge++) {
            if (!hasExposedGlass(level, pos.relative(axes.edge(edge)), glass, face)) {
                mask |= 1 << edge;
            }
        }
        for (int corner = 0; corner < CORNER_COUNT; corner++) {
            int next = (corner + 1) % EDGE_COUNT;
            // 角块要么补齐可见边的端点，要么在四边都已连通的面上勾出缺失的对角邻块。
            if ((mask & ((1 << corner) | (1 << next))) != 0
                || !hasExposedGlass(level, pos.relative(axes.edge(corner)).relative(axes.edge(next)), glass, face)) {
                mask |= 1 << (EDGE_COUNT + corner);
            }
        }
        return mask;
    }

    private static boolean hasExposedGlass(BlockAndTintGetter level, BlockPos pos, Block glass, Direction face) {
        return level.getBlockState(pos).is(glass) && !level.getBlockState(pos.relative(face)).is(glass);
    }

    /** 一个方块位置上按各面掩码选出的边框面 */
    private final class FramePart implements BlockStateModelPart {
        private final int[] masks;

        private FramePart(int[] masks) {
            this.masks = masks;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? List.of() : quadsByFace.get(direction).get(masks[direction.ordinal()]);
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean useAmbientOcclusion() {
            return template.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return template.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return template.materialFlags();
        }
    }

    private record FaceAxes(Direction right, Direction down) {
        // 与原版 BlockElement 在立方体各面上的 UV 朝向一致。
        private static final Map<Direction, FaceAxes> BY_FACE = Map.of(
            Direction.DOWN, new FaceAxes(Direction.EAST, Direction.NORTH),
            Direction.UP, new FaceAxes(Direction.EAST, Direction.SOUTH),
            Direction.NORTH, new FaceAxes(Direction.WEST, Direction.DOWN),
            Direction.SOUTH, new FaceAxes(Direction.EAST, Direction.DOWN),
            Direction.WEST, new FaceAxes(Direction.SOUTH, Direction.DOWN),
            Direction.EAST, new FaceAxes(Direction.NORTH, Direction.DOWN)
        );

        private static FaceAxes forFace(Direction face) {
            return BY_FACE.get(face);
        }

        private Direction edge(int index) {
            return switch (index) {
                case 0 -> down.getOpposite();
                case 1 -> right;
                case 2 -> down;
                case 3 -> right.getOpposite();
                default -> throw new IllegalArgumentException("Invalid edge index " + index);
            };
        }
    }

    private record Rect(int left, int top, int right, int bottom) {
        private BakedQuad bake(BakedQuad.MaterialInfo material, Direction face, FaceAxes axes) {
            Vector3f from = new Vector3f();
            Vector3f to = new Vector3f(16);
            setBounds(from, to, axes.right(), left, right);
            setBounds(from, to, axes.down(), top, bottom);
            CuboidFace.UVs uvs = new CuboidFace.UVs(left, top, right, bottom);
            return FaceBakery.bakeQuad(NO_INTERNING, from, to, uvs, Quadrant.R0, material, face,
                BlockModelRotation.IDENTITY, null, ExtraFaceData.DEFAULT);
        }

        private static void setBounds(Vector3f from, Vector3f to, Direction axis, int min, int max) {
            int component = axis.getAxis().ordinal();
            boolean forward = axis.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            from.setComponent(component, forward ? min : 16 - max);
            to.setComponent(component, forward ? max : 16 - min);
        }
    }
}
