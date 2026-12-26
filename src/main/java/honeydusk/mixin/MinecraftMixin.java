package honeydusk.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import honeydusk.light.LightVolume;
import honeydusk.light.DynamicLights;
import honeydusk.light.PostLights;
import honeydusk.render.EarlyClasses;
import honeydusk.render.EntityPace;
import honeydusk.render.GroundOcclusion;
import honeydusk.render.TerrainBatches;
import honeydusk.render.WeatherColumns;
import honeydusk.gui.ItemPlay;
import honeydusk.Keys;
import honeydusk.IrisPacks;
import honeydusk.budget.WorldScale;
import honeydusk.burden.Burden;
import honeydusk.hud.Helpers;
import honeydusk.photo.PhotoMode;
import honeydusk.visuals.Ambience;
import honeydusk.visuals.Atmosphere;
import honeydusk.visuals.CameraMotion;
import honeydusk.visuals.Gusts;
import honeydusk.visuals.Shards;
import honeydusk.visuals.WaterAir;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow public ClientLevel level;
    @Unique private ClientLevel honeydusk$level;

    @Inject(method = "tick", at = @At("TAIL"))
    private void honeydusk$tick(CallbackInfo info) {
        IrisPacks.look();
        EarlyClasses.begin();
        if (level != honeydusk$level) {
            // what was remembered of a world goes with it
            honeydusk$level = level;
            ItemPlay.forget();
            PostLights.forget();
            WeatherColumns.forget();
            TerrainBatches.forget();
            EntityPace.letGo();
            WorldScale.enter();
            Burden.moved(level == null);
        }
        Keys.tick((Minecraft) (Object) this);
        PhotoMode.tick((Minecraft) (Object) this);
        DynamicLights.tick((Minecraft) (Object) this);
        LightVolume.tick((Minecraft) (Object) this);
        GroundOcclusion.tick((Minecraft) (Object) this);
        Atmosphere.tick((Minecraft) (Object) this);
        Ambience.tick((Minecraft) (Object) this);
        Gusts.tick((Minecraft) (Object) this);
        Shards.tick((Minecraft) (Object) this);
        WaterAir.tick((Minecraft) (Object) this);
        CameraMotion.tick((Minecraft) (Object) this);
        Helpers.tick((Minecraft) (Object) this);
    }
}
