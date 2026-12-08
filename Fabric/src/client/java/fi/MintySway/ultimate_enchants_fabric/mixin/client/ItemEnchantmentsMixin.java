package fi.MintySway.ultimate_enchants_fabric.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import fi.MintySway.ultimate_enchants_fabric.client.EnchantTooltips;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(ItemEnchantments.class)
public abstract class ItemEnchantmentsMixin {

    // Each enchantment line is built by getFullname and then passed to the tooltip consumer. Remember our description
    // when the name is built, then emit it right after the name, so it sits under its enchantment instead of at the
    // bottom of the tooltip. This covers both items and enchanted books, and vanilla already skips hidden enchantments.
    @WrapOperation(method = "addToTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;getFullname(Lnet/minecraft/core/Holder;I)Lnet/minecraft/network/chat/Component;"))
    private Component ultimate_enchants_mod$rememberDescription(Holder<Enchantment> enchantment, int level,
                                                                 Operation<Component> original,
                                                                 @Share("description") LocalRef<Component> description) {
        description.set(EnchantTooltips.description(enchantment, level));
        return original.call(enchantment, level);
    }

    @WrapOperation(method = "addToTooltip", at = @At(value = "INVOKE",
            target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private void ultimate_enchants_mod$addDescription(Consumer<Component> consumer, Object line,
                                                      Operation<Void> original,
                                                      @Share("description") LocalRef<Component> description) {
        original.call(consumer, line);
        if (description.get() != null) {
            consumer.accept(description.get());
            description.set(null);
        }
    }
}
