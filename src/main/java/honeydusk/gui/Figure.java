package honeydusk.gui;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

final class Figure {
    private static final String NAME = "Exocutor";
    private static CompletableFuture<Optional<PlayerSkin>> asked;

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
        return known != null && known.isPresent() ? known.get() : DefaultPlayerSkin.getDefaultSkin();
    }

    private static Model.Simple wide, slim;

    private Figure() {}

    static Model<?> model() {
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
            slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
        }
        return skin().model() == PlayerModelType.SLIM ? slim : wide;
    }

    static void draw(GuiGraphicsExtractor graphics, Model<?> model, float scale, float tilt, float turn, float pivot, int left, int top, int right, int bottom) {
        graphics.skin((Model.Simple) model, skin().body().texturePath(), scale, tilt, turn, pivot, left, top, right, bottom);
    }
}
