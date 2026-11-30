package stellar.mixin;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import stellar.Stellar;

@Mixin(value = ScrollForgeMenu.class, remap = false)
public abstract class ScrollForgeInk {
    @ModifyVariable(method = "setupResultSlot", at = @At("HEAD"), argsOnly = true, remap = false)
    private AbstractSpell stellar$checkInk(AbstractSpell selection) {
        var menu = (ScrollForgeMenu)(Object)this;
        if (!menu.getFocusSlot().getItem().is(Items.NETHER_STAR) // Nether star
                || menu.getInkSlot().getItem().is(ItemRegistry.INK_LEGENDARY.get())
                || selection == null || selection == SpellRegistry.none()) return selection;
        return Stellar.SCHOOL.equals(selection.getSchoolType().getId()) ? SpellRegistry.none() : selection;
    }
}
