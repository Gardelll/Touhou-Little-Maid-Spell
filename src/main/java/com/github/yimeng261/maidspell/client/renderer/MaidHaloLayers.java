package com.github.yimeng261.maidspell.client.renderer;

import com.github.tartaricacid.touhoulittlemaid.api.event.client.AddMaidLayerEvent;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.EntityMaidRenderer;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.state.EntityMaidRenderState;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.client.renderer.layer.GeckoLayerDreamCatCrystalHalo;
import com.github.yimeng261.maidspell.client.renderer.layer.GeckoLayerTransmogHalo;
import com.github.yimeng261.maidspell.client.renderer.layer.MaidHaloRenderPriority;
import com.github.yimeng261.maidspell.item.bauble.transmogNecklace.TransmogHaloStyle;
import com.github.yimeng261.maidspell.item.bauble.transmogNecklace.TransmogNecklace;
import com.github.yimeng261.maidspell.item.bauble.transmogNecklace.TransmogNecklaceBauble;
import com.github.yimeng261.maidspell.task.SpellCombatFarTask;
import com.github.yimeng261.maidspell.task.SpellCombatMeleeTask;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * 女仆头顶光环的渲染层登记。
 * <p>
 * 渲染层只拿得到渲染状态、拿不到实体，所以该画哪种光环在提取渲染状态时就算好写进去；
 * 雕像、手办等不经实体提取的渲染状态里没有这两项，自然不画光环。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class MaidHaloLayers {
    /** 梦云水晶光环的贴图序号，按女仆当前任务取；不画时没有这一项 */
    public static final ContextKey<Integer> DREAM_HALO = new ContextKey<>(id("dream_halo"));
    /** 幻化项链选中的光环样式；不画时没有这一项 */
    public static final ContextKey<TransmogHaloStyle> TRANSMOG_HALO = new ContextKey<>(id("transmog_halo"));

    private MaidHaloLayers() {
    }

    @SubscribeEvent
    public static void onAddMaidLayers(AddMaidLayerEvent.Gecko event) {
        event.getRenderer().addLayer(new GeckoLayerDreamCatCrystalHalo(event.getContext()));
        event.getRenderer().addLayer(new GeckoLayerTransmogHalo(event.getContext()));
    }

    @SubscribeEvent
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(EntityMaidRenderer.class, MaidHaloLayers::extractHalo);
    }

    private static void extractHalo(EntityMaid maid, EntityMaidRenderState state) {
        state.setRenderData(DREAM_HALO, MaidHaloRenderPriority.shouldRenderDreamHalo(maid) ? dreamHaloIndex(maid) : null);
        state.setRenderData(TRANSMOG_HALO, MaidHaloRenderPriority.shouldRenderTransmogHalo(maid) ? transmogStyle(maid) : null);
    }

    private static int dreamHaloIndex(EntityMaid maid) {
        Identifier taskUid = maid.getTask().getUid();
        if (SpellCombatFarTask.UID.equals(taskUid)) {
            return 2;
        }
        if (SpellCombatMeleeTask.UID.equals(taskUid)) {
            return 1;
        }
        return 0;
    }

    private static TransmogHaloStyle transmogStyle(EntityMaid maid) {
        ItemStack necklace = TransmogNecklaceBauble.findTransmogNecklace(maid);
        return necklace.isEmpty() ? null : TransmogNecklace.getSelectedStyle(necklace);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, path);
    }
}
