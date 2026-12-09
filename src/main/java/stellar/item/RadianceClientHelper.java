package stellar.item;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * 纯客户端辅助类：将对 {@link Minecraft}、{@code LocalPlayer} 与 {@link Screen} 的引用隔离在此类中，
 * 避免独立服务端（Dedicated Server）加载 {@link RadianceArmorItem} 时触发 {@code RuntimeDistCleaner} 崩溃。
 */
final class RadianceClientHelper {
    private RadianceClientHelper() {}

    static boolean localPlayerHasFullSet() {
        return RadianceArmorItem.hasFullSet(Minecraft.getInstance().player);
    }

    static boolean isShiftDown() {
        return Screen.hasShiftDown();
    }
}
