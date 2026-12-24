package honeydusk.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class Sounds {
    private Sounds() {}

    private static void play(Object sound, float pitch, float volume) {
        Holder<SoundEvent> event = Holder.direct(switch (sound) {
            case String name -> SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(name));
            case Holder<?> holder -> (SoundEvent) holder.value();
            default -> (SoundEvent) sound;
        });
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    public static void blip() { play(SoundEvents.NOTE_BLOCK_BIT, 1.7f, 0.22f); }

    public static void paw() { play("block.wool.step", 1.5f, 0.6f); }

    public static void mew(float share) { play("entity.baby_cat.ambient", 0.95f + 0.4f * share, 0.45f); }

    public static void line() { play("ui.hud.bubble_pop", 1.55f, 0.3f); }

    public static void point() { play(SoundEvents.NOTE_BLOCK_HAT, 1.9f, 0.12f); }

    public static void set(boolean on) {
        play(SoundEvents.UI_BUTTON_CLICK, on ? 1.25f : 0.85f, 0.45f);
        if (on) play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.7f, 0.22f);
    }

    public static void step(float share) { play(SoundEvents.NOTE_BLOCK_HAT, 0.9f + 0.9f * share, 0.3f); }

    public static void tick(float share) { play(SoundEvents.NOTE_BLOCK_HAT, 1.1f + 0.8f * share, 0.11f); }

    public static void roll(float share) { play(SoundEvents.NOTE_BLOCK_HAT, 1.35f + 0.3f * share, 0.06f); }

    public static void end() { play(SoundEvents.NOTE_BLOCK_BASEDRUM, 1.4f, 0.18f); }

    public static void open() { play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.15f, 0.3f); }

    public static void shut() { play(SoundEvents.BOOK_PUT, 1.3f, 0.4f); }

    public static void tap() { play(SoundEvents.SLIME_SQUISH_SMALL, 1.7f, 0.18f); }

    public static void jump() { play(SoundEvents.SLIME_JUMP_SMALL, 1.5f, 0.22f); }

    public static void land() { play("block.wool.fall", 1.2f, 0.5f); }

    public static void remark(boolean glad) { play(SoundEvents.NOTE_BLOCK_PLING, glad ? 1.6f : 0.8f, 0.22f); }

    public static void page() { play(SoundEvents.BOOK_PAGE_TURN, 1.45f, 0.5f); }

    public static void all(boolean on) { play(on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 1.6f, 0.35f); }

    public static void talk(int letter) { play(SoundEvents.NOTE_BLOCK_BIT, 1.35f + (letter * 7 % 5) * 0.09f, 0.16f); }

    public static void hello() { play(SoundEvents.NOTE_BLOCK_BELL, 1.5f, 0.4f); }

    public static void stretch(float share) { play(SoundEvents.SLIME_SQUISH_SMALL, 0.7f + 0.9f * share, 0.4f); }

    public static void snap(float share) { play("block.slime_block.place", 1.5f - 0.5f * share, 0.3f + 0.4f * share); }

    public static void cross(boolean intoDusk) { play(SoundEvents.ENDERMAN_TELEPORT, intoDusk ? 1.35f : 0.85f, 0.28f); }

    public static void look(int which) { play(SoundEvents.NOTE_BLOCK_CHIME, 0.9f + 0.2f * which, 0.5f); }

    public static void shutter(boolean closing) {
        play(SoundEvents.BOOK_PUT, closing ? 1.75f : 2.0f, closing ? 0.45f : 0.25f);
        play(SoundEvents.NOTE_BLOCK_HAT, closing ? 0.95f : 1.4f, closing ? 0.35f : 0.22f);
    }

    public static void press() { play(SoundEvents.UI_BUTTON_CLICK, 1.0f, 0.4f); }
}