package com.github.yimeng261.maidspell.stagewright.scenes;

import at.minecraftschurli.mods.arsmagicalegacy.api.constants.AMRegistries;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.Spell;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellDataComponentMap;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellGrammar;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellPart;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellShapeGroup;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMDataComponents;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMItems;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMSpells;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 用代码拼出 Ars Magica: Legacy 的法术与法术物品，不经铭刻台与祭坛。 */
final class ArsMagicaFixtures {
    static final String PROJECTILE = "arsmagicalegacy:projectile";
    static final String BEAM = "arsmagicalegacy:beam";
    static final String AREA_OF_EFFECT = "arsmagicalegacy:area_of_effect";
    static final String MAGIC_DAMAGE = "arsmagicalegacy:magic_damage";
    static final String IGNITION = "arsmagicalegacy:ignition";

    /** 最简单的瞬发伤害法术：法术弹命中后造成魔法伤害。 */
    static final String BOLT_ID = PROJECTILE + "|" + MAGIC_DAMAGE;
    /** 最简单的持续型伤害法术：光束指着的实体受到魔法伤害。 */
    static final String BEAM_ID = BEAM + "|" + MAGIC_DAMAGE;
    /** 法术弹命中后以范围形状波及周围，造成魔法伤害并点燃。 */
    static final String BLAST_ID = PROJECTILE + "," + AREA_OF_EFFECT + "|" + MAGIC_DAMAGE + "," + IGNITION;

    private ArsMagicaFixtures() {
    }

    static Spell bolt() {
        return spell(List.of(AMSpells.PROJECTILE.get()), List.of(AMSpells.MAGIC_DAMAGE.get()));
    }

    static Spell beam() {
        return spell(List.of(AMSpells.BEAM.get()), List.of(AMSpells.MAGIC_DAMAGE.get()));
    }

    static Spell blast() {
        return spell(List.of(AMSpells.PROJECTILE.get(), AMSpells.AREA_OF_EFFECT.get()),
                List.of(AMSpells.MAGIC_DAMAGE.get(), AMSpells.IGNITION.get()));
    }

    /** 触碰加魔法伤害：只够得着贴身的目标。 */
    static Spell touch() {
        return spell(List.of(AMSpells.TOUCH.get()), List.of(AMSpells.MAGIC_DAMAGE.get()));
    }

    /** 法术弹带治疗、生命恢复与缓慢：一增益一减益，用来分辨对友军放行了哪些部件。 */
    static Spell mixedBlessing() {
        return spell(List.of(AMSpells.PROJECTILE.get()),
                List.of(AMSpells.HEAL.get(), AMSpells.REGENERATION.get(), AMSpells.SLOWNESS.get()));
    }

    /** 自身加闪现：女仆放出来只会把自己往前传走。 */
    static Spell selfBlink() {
        return spell(List.of(AMSpells.SELF.get()), List.of(AMSpells.BLINK.get()));
    }

    /** 这个注册名对应着一个已注册的法术部件。 */
    static boolean isSpellPart(String id) {
        return AMRegistries.SPELL_PARTS.containsKey(Identifier.parse(id));
    }

    static Spell spell(List<SpellPart> shape, List<SpellPart> grammar) {
        return new Spell(Optional.empty(), Optional.empty(), List.of(SpellShapeGroup.of(shape)), 0,
                SpellGrammar.of(grammar), SpellDataComponentMap.EMPTY);
    }

    /** 装着这个法术的单个法术物品。 */
    static ItemStack spellItem(Spell spell) {
        ItemStack stack = new ItemStack(AMItems.SPELL.get());
        stack.set(AMDataComponents.SPELL, spell);
        return stack;
    }

    /** 快捷栏依次放着 hotbar 里的法术、第一个存放格放着 stored 的法术书。 */
    static ItemStack spellBook(ItemLike book, List<Spell> hotbar, Spell stored) {
        List<ItemStack> slots = new ArrayList<>();
        for (int slot = 0; slot < 8; slot++) {
            slots.add(slot < hotbar.size() ? spellItem(hotbar.get(slot)) : ItemStack.EMPTY);
        }
        slots.add(spellItem(stored));
        ItemStack stack = new ItemStack(book);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
        return stack;
    }
}
