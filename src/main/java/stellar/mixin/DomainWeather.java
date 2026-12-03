package stellar.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import stellar.domain.client.DomainRenderer;

@Mixin(LevelRenderer.class)
public abstract class DomainWeather {
    @Inject(method="renderSnowAndRain",at=@At("HEAD"),cancellable=true)
    private void stellar$drySky(LightTexture light,float partial,double x,double y,double z,CallbackInfo ci) {
        var level=Minecraft.getInstance().level;
        if (level!=null && y>level.getMaxBuildHeight() && DomainRenderer.layerAt(level,x,y,z)!=null) ci.cancel();
    }

    @Inject(method="tickRain",at=@At("HEAD"),cancellable=true)
    private void stellar$quietSky(Camera camera,CallbackInfo ci) {
        var level=Minecraft.getInstance().level;
        var p=camera.getPosition();
        if (level!=null && p.y>level.getMaxBuildHeight() && DomainRenderer.layerAt(level,p.x,p.y,p.z)!=null) ci.cancel();
    }
}
