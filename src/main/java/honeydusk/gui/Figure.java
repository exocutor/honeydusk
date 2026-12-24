package honeydusk.gui;

import com.mojang.blaze3d.platform.NativeImage;
import honeydusk.render.Picture;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

final class Figure {
    private static final String NAME = "Exocutor";
    private static Identifier own;
    private static CompletableFuture<Optional<PlayerSkin>> asked;

    // what the figure wears until the game has fetched its skin of today
    private static Identifier own() {
        if (own == null) {
            own = DefaultPlayerSkin.getDefaultSkin().body().texturePath();
            try (var stream = Figure.class.getResourceAsStream("/assets/honeydusk/textures/gui/author.png")) {
                var name = Identifier.fromNamespaceAndPath("honeydusk", "gui_author");
                Picture.show("Honeydusk author", name, NativeImage.read(stream));
                own = name;
            } catch (java.io.IOException | RuntimeException unreadable) {
                // the game's own figure stands in
            }
        }
        return own;
    }

    private static PlayerSkin skin() {
        var game = Minecraft.getInstance();
        if (asked == null) {
            asked = CompletableFuture.supplyAsync(() -> {
                var services = game.services();
                var found = services.profileResolver().fetchByName(NAME);
                if (found.isEmpty()) return Optional.<PlayerSkin>empty();
                var whole = services.sessionService().fetchProfile(found.get().id(), true);
                return game.getSkinManager().get(whole != null ? whole.profile() : found.get()).join();
            }, Util.nonCriticalIoPool()).exceptionally(failed -> Optional.empty());
        }
        var known = asked.getNow(Optional.empty());
        return known == null ? null : known.orElse(null);
    }

    private static Model.Simple wide, slim;

    private Figure() {}

    static Model<?> model() {
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
            slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        }
        var skin = skin();
        return skin == null || skin.model() == PlayerModelType.SLIM ? slim : wide;
    }

    static void draw(GuiGraphicsExtractor graphics, Model<?> model, float scale, float tilt, float turn, float pivot, int left, int top, int right, int bottom) {
        if (graphics instanceof Canvas canvas) canvas.settle();
        var skin = skin();
        graphics.skin((Model.Simple) model, skin == null ? own() : skin.body().texturePath(), scale, tilt, turn, pivot, left, top, right, bottom);
    }
}
