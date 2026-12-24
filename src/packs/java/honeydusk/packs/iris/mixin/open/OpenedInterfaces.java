package honeydusk.packs.iris.mixin.open;

import org.spongepowered.asm.mixin.Mixin;

/**
 * What OpenedClasses is for the interfaces among them.
 */
@Mixin(targets = {
	"net.minecraft.client.OptionInstance$ValueSet",
	"net.minecraft.client.Options$FieldAccess"
})
public interface OpenedInterfaces {
}
