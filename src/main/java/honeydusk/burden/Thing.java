package honeydusk.burden;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

// whatever time is booked to: a creature, a block with a look of its own, or an account for work that stands nowhere
public final class Thing {
    final String name;
    final Kind kind;
    final Object body;
    final int era;
    // nanoseconds since they were last collected, in the ticks and in the frame itself, and the clock reads each of them held
    long ticked, drawn;
    int reads, turns;
    // nanoseconds on the card, in the frames followed draw by draw
    double carded;
    // the parts it gave to the frame being followed, the corners of it that went up to the card, and the pixels it covers at most
    int parts;
    double corners;
    float pixels;
    long met;
    // sums that fade with time
    double ticks, frames, card;
    // milliseconds a frame handed over from an account, and how many of its kind it stands for
    double given, givenCard;
    int many = 1;
    double x, y, z;
    float wide = 1.0f, tall = 1.0f;
    Place place;

    Thing(String name) {
        this.name = name;
        kind = null;
        body = null;
        era = 0;
    }

    Thing(Kind kind, Object body, int era) {
        name = null;
        this.kind = kind;
        this.body = body;
        this.era = era;
        stand();
    }

    Thing(Kind kind, int era) {
        name = null;
        this.kind = kind;
        body = null;
        this.era = era;
    }

    // takes down where it stands now
    void stand() {
        if (body instanceof Entity entity) {
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
            wide = entity.getBbWidth();
            tall = entity.getBbHeight();
        } else if (body instanceof BlockEntity block) {
            var at = block.getBlockPos();
            x = at.getX() + 0.5;
            y = at.getY();
            z = at.getZ() + 0.5;
        }
    }

    // how much of the picture it covers at most, asked once in a frame
    float pixels() {
        if (kind == null) return 0.0f;
        if (pixels < 0.0f) pixels = Eye.covers(this);
        return pixels;
    }

    boolean gone() { return body instanceof Entity entity ? entity.isRemoved() : body instanceof BlockEntity block && block.isRemoved(); }
}
