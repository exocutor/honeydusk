package honeydusk.render;

import java.util.concurrent.atomic.AtomicLong;

// how late a section's build was asked for: what is on screen gives way only to a later one
public interface MeshOrder {
    AtomicLong ASKED = new AtomicLong();

    long honeydusk$asked();

    void honeydusk$asked(long asked);
}
