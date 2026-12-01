package stellar.mixin.compat;

import java.util.*;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;

public final class BossMixinPlugin implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        var mods = LoadingModList.get();
        if (mixin.contains("Apollyon") || mixin.endsWith("IceHermitCap"))
            return mods.getModFileById("revelationfix") != null;
        if (mixin.endsWith("GoetyCap")) return mods.getModFileById("goety") != null;
        if (mixin.endsWith("CataclysmCap")) return mods.getModFileById("cataclysm") != null;
        return true;
    }
    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> ours, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
