package com.github.yimeng261.maidspell.client.event;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.item.MaidSpellItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 当女仆佩戴狐叶饰品且主人在附近流体表面行走时，
 * 在女仆和主人之间绘制一道信标光柱，颜色随距离渐变。
 * <p>
 * 提交几何体时读不到世界，光柱的顶点在提取世界渲染状态时算好，随渲染状态带到提交阶段。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public class FoxLeafBeamRenderEvent {

    private static final float BEAM_WIDTH = 0.22F;
    private static final ContextKey<List<Beam>> BEAMS =
            new ContextKey<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "fox_leaf_beams"));

    /** 一道光柱：相对摄像机的四个顶点与颜色 */
    private record Beam(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float r, float g, float b, float alpha) {
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = event.getLevel();
        List<Beam> beams = new ArrayList<>();
        event.getRenderState().setRenderData(BEAMS, beams);
        if (mc.player == null) {
            return;
        }

        Vec3 cameraPos = event.getCamera().position();
        long gameTime = level.getGameTime();
        float partialTick = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        for (EntityMaid maid : level.getEntitiesOfClass(EntityMaid.class,
                mc.player.getBoundingBox().inflate(48.0D))) {
            if (!maid.isAlive()) {
                continue;
            }
            boolean hasFloatingLeaf = ItemsUtil.hasBaubleItemInMaid(maid, MaidSpellItems.FLOATING_FOX_LEAF.get());
            boolean hasMoltenLeaf = ItemsUtil.hasBaubleItemInMaid(maid, MaidSpellItems.MOLTEN_FOX_LEAF.get());

            if (!hasFloatingLeaf && !hasMoltenLeaf) {
                continue;
            }

            LivingEntity owner = maid.getOwner();
            if (!(owner instanceof Player) && maid.getOwnerReference() != null
                    && maid.getOwnerReference().getUUID().equals(mc.player.getUUID())) {
                owner = mc.player;
            }
            if (!(owner instanceof Player)) {
                continue;
            }

            BlockPos ownerPos = owner.blockPosition();
            FluidState feetFluid = level.getFluidState(ownerPos);
            FluidState belowFluid = level.getFluidState(ownerPos.below());

            boolean onWater = feetFluid.is(FluidTags.WATER) || belowFluid.is(FluidTags.WATER);
            boolean onLava = feetFluid.is(FluidTags.LAVA) || belowFluid.is(FluidTags.LAVA);
            boolean renderBeam = (hasFloatingLeaf && onWater) || (hasMoltenLeaf && onLava);

            if (!renderBeam) {
                continue;
            }

            double range = hasFloatingLeaf ? Config.floatingFoxLeafOwnerRange : Config.moltenFoxLeafOwnerRange;
            double distSqr = owner.distanceToSqr(maid);
            if (distSqr > range * range) {
                continue;
            }

            Beam beam = beamBetween(cameraPos, maid, owner, distSqr, range, gameTime, partialTick);
            if (beam != null) {
                beams.add(beam);
            }
        }
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        List<Beam> beams = event.getLevelRenderState().getRenderData(BEAMS);
        if (beams == null) {
            return;
        }
        for (Beam beam : beams) {
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.lightning(),
                    (pose, buffer) -> {
                        addVertex(buffer, pose, beam.p0, beam);
                        addVertex(buffer, pose, beam.p1, beam);
                        addVertex(buffer, pose, beam.p2, beam);
                        addVertex(buffer, pose, beam.p3, beam);
                    });
        }
    }

    private static Beam beamBetween(Vec3 cameraPos, EntityMaid maid, LivingEntity owner,
                                    double distSqr, double range, long gameTime, float partialTick) {
        float maidHeight = maid.getBbHeight();
        float ownerHeight = owner.getBbHeight();

        Vec3 start = getInterpolatedPos(maid, partialTick).add(0.0D, maidHeight * 0.55D, 0.0D);
        Vec3 end = getInterpolatedPos(owner, partialTick).add(0.0D, ownerHeight * 0.55D, 0.0D);

        Vec3 mid = start.add(end).scale(0.5);
        Vec3 beamDir = end.subtract(start);
        double beamLength = beamDir.length();
        if (beamLength < 0.01) {
            return null;
        }
        beamDir = beamDir.normalize();

        Vec3 toCamera = cameraPos.subtract(mid).normalize();
        Vec3 right = beamDir.cross(toCamera);
        double rightLen = right.length();
        if (rightLen < 0.001) {
            return null;
        }
        right = right.scale(BEAM_WIDTH * 0.5 / rightLen);

        // 距离颜色：绿 → 黄绿 → 橙 → 红
        float ratio = (float) (Math.sqrt(distSqr) / range);
        float r, g, b;
        if (ratio < 0.33f) {
            float t = ratio / 0.33f;
            r = t;
            g = 1.0f;
            b = 0.2f * (1.0f - t);
        } else if (ratio < 0.66f) {
            float t = (ratio - 0.33f) / 0.33f;
            r = 1.0f;
            g = 1.0f - t * 0.4f;
            b = 0.0f;
        } else {
            float t = Math.min((ratio - 0.66f) / 0.34f, 1.0f);
            r = 1.0f;
            g = 0.6f * (1.0f - t);
            b = 0.1f * t;
        }
        float pulse = 0.85f + 0.15f * (float) Math.sin((gameTime + partialTick) * 0.25f);
        float alpha = (0.55f - ratio * 0.28f) * pulse;
        alpha = Math.max(0.18f, Math.min(alpha, 0.62f));

        double halfLen = beamLength * 0.5;
        Vec3 beamOffset = beamDir.scale(halfLen);

        Vec3 p0 = mid.subtract(right).subtract(beamOffset).subtract(cameraPos);
        Vec3 p1 = mid.add(right).subtract(beamOffset).subtract(cameraPos);
        Vec3 p2 = mid.add(right).add(beamOffset).subtract(cameraPos);
        Vec3 p3 = mid.subtract(right).add(beamOffset).subtract(cameraPos);

        return new Beam(p0, p1, p2, p3, r, g, b, alpha);
    }

    private static Vec3 getInterpolatedPos(LivingEntity entity, float partialTick) {
        double x = entity.xo + (entity.getX() - entity.xo) * partialTick;
        double y = entity.yo + (entity.getY() - entity.yo) * partialTick;
        double z = entity.zo + (entity.getZ() - entity.zo) * partialTick;
        return new Vec3(x, y, z);
    }

    private static void addVertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 position, Beam beam) {
        buffer.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                .setColor(beam.r, beam.g, beam.b, beam.alpha);
    }
}
