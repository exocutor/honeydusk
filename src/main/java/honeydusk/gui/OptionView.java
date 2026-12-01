package honeydusk.gui;

import java.util.List;
import net.minecraft.network.chat.Component;

public interface OptionView {
    Component honeydusk$caption();

    Component honeydusk$text(Object value);

    boolean honeydusk$slides();

    double honeydusk$share(Object value);

    Object honeydusk$valueAt(double share);

    List<Object> honeydusk$choices();
}