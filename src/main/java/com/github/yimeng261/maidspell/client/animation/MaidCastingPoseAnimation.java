package com.github.yimeng261.maidspell.client.animation;

import com.github.tartaricacid.simplebedrockmodel.client.bedrock.model.BedrockPart;
import com.github.tartaricacid.touhoulittlemaid.api.animation.IAnimation;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.state.EntityMaidRenderState;
import net.minecraft.util.Mth;

import java.util.HashMap;

/**
 * 传统模型（Simple Bedrock Model）的施法姿势：吟唱时举起主手，持续施法时双手前推。
 * 排在模型自带动画之后执行，只改手臂。
 */
public class MaidCastingPoseAnimation implements IAnimation<EntityMaidRenderState> {
    @Override
    public void setupAnimation(EntityMaidRenderState state, HashMap<String, BedrockPart> models) {
        MaidCastingPose pose = state.getRenderData(MaidCastingPose.RENDER_KEY);
        if (pose == null || pose == MaidCastingPose.NONE) {
            return;
        }
        BedrockPart armLeft = models.get("armLeft");
        BedrockPart armRight = models.get("armRight");
        float sway = Mth.sin(state.ageInTicks * 0.3F) * 0.06F;
        if (pose == MaidCastingPose.CHANNEL) {
            if (armLeft != null) {
                armLeft.xRot = -1.45F + sway;
                armLeft.yRot = 0.35F;
            }
            if (armRight != null) {
                armRight.xRot = -1.45F - sway;
                armRight.yRot = -0.35F;
            }
        } else if (armRight != null) {
            armRight.xRot = -2.2F + sway;
            armRight.zRot = armRight.getInitRotZ() - 0.15F;
        }
    }
}
