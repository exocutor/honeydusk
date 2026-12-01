package honeydusk.mixin;

import honeydusk.gui.OptionView;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(OptionInstance.class)
@SuppressWarnings({"rawtypes", "unchecked"})
abstract class OptionInstanceMixin<T> implements OptionView {
    @Shadow @Final private Component caption;
    @Shadow @Final private Function<T, Component> toString;

    @Unique private Method honeydusk$toSlider, honeydusk$fromSlider, honeydusk$list;
    @Unique private Object honeydusk$values;

    @Unique
    private Object honeydusk$values() {
        if (honeydusk$values == null) {
            honeydusk$values = ((OptionInstance) (Object) this).values();
            for (var method : honeydusk$values.getClass().getMethods()) {
                if (method.isBridge() || method.isSynthetic()) continue;
                switch (method.getName()) {
                    case "toSliderValue" -> honeydusk$toSlider = method;
                    case "fromSliderValue" -> honeydusk$fromSlider = method;
                    case "valueListSupplier" -> honeydusk$list = method;
                    default -> { continue; }
                }
                method.setAccessible(true);
            }
        }
        return honeydusk$values;
    }

    @Unique
    private static Object honeydusk$ask(Method ability, Object values, Object... with) {
        try {
            return ability.invoke(values, with);
        } catch (ReflectiveOperationException | RuntimeException refused) {
            return null;
        }
    }

    @Override public Component honeydusk$caption() { return caption; }

    @Override public Component honeydusk$text(Object value) { return toString.apply((T) value); }

    @Override public boolean honeydusk$slides() {
        honeydusk$values();
        return honeydusk$toSlider != null && honeydusk$fromSlider != null;
    }

    @Override public double honeydusk$share(Object value) {
        return honeydusk$slides() && honeydusk$ask(honeydusk$toSlider, honeydusk$values, value) instanceof Double share ? share : 0.0;
    }

    @Override public Object honeydusk$valueAt(double share) {
        return honeydusk$slides() ? honeydusk$ask(honeydusk$fromSlider, honeydusk$values, share) : null;
    }

    @Override public List<Object> honeydusk$choices() {
        honeydusk$values();
        return honeydusk$list != null && honeydusk$ask(honeydusk$list, honeydusk$values) instanceof CycleButton.ValueListSupplier supplier
                ? supplier.getSelectedList() : List.of();
    }
}