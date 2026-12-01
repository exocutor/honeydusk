package honeydusk.mixin;

import honeydusk.gui.OptionView;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(OptionInstance.class)
@SuppressWarnings({"rawtypes", "unchecked"})
abstract class OptionInstanceMixin<T> implements OptionView {
    @Shadow @Final private Component caption;
    @Shadow @Final private Function<T, Component> toString;
    @Shadow @Final private OptionInstance.ValueSet<T> values;

    @Override public Component honeydusk$caption() { return caption; }

    @Override public Component honeydusk$text(Object value) { return toString.apply((T) value); }

    @Override public boolean honeydusk$slides() { return values instanceof OptionInstance.SliderableValueSet; }

    @Override public double honeydusk$share(Object value) {
        return values instanceof OptionInstance.SliderableValueSet slider ? slider.toSliderValue(value) : 0.0;
    }

    @Override public Object honeydusk$valueAt(double share) {
        return values instanceof OptionInstance.SliderableValueSet slider ? slider.fromSliderValue(share) : null;
    }

    @Override public List<Object> honeydusk$choices() {
        return values instanceof OptionInstance.CycleableValueSet cycle ? cycle.valueListSupplier().getSelectedList() : List.of();
    }
}