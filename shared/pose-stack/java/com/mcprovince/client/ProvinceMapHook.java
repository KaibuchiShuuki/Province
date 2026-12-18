package com.mcprovince.client;

import com.mcprovince.McProvince;
import com.mcprovince.client.render.ProvinceMapOverlay;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Observe Xaero screens without mixing into GuiMap's very large render method. */
public final class ProvinceMapHook {

    /** Xaero 世界地图界面的类名 —— 不直接引用类，免得类加载时机上出岔子。 */
    private static final String GUI_MAP_CLASS = "xaero.map.gui.GuiMap";

    private ProvinceMapHook() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((minecraft, screen, scaledWidth, scaledHeight) -> {
            if (!isGuiMap(screen)) {
                return;
            }
            // 每次 init 都要重新挂：从树状图 setScreen 回来时 GuiMap 会再走一遍 init，
            // 而 Fabric 的 per-screen 事件活不过那一趟往返，判重会让图层从此不再出现。
            ScreenEvents.afterRender(screen).register(ProvinceMapHook::renderOverlay);
        });
    }

    /** 沿着继承链找 Xaero 的世界地图界面。 */
    private static boolean isGuiMap(Screen screen) {
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            if (GUI_MAP_CLASS.equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    /** 读 Xaero 的 private double 字段；读不到就给 0，绝不把地图界面拖崩。 */
    private static final ClassValue<java.util.Map<String, Field>> CAMERA = new ClassValue<>() {
        @Override protected java.util.Map<String, Field> computeValue(Class<?> type) {
            var result = new java.util.HashMap<String, Field>();
            for (String name : new String[] {"cameraX", "cameraZ", "scale", "screenScale"}) {
                for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                    try {
                        Field field = c.getDeclaredField(name);
                        if (field.trySetAccessible()) result.put(name, field);
                        break;
                    } catch (NoSuchFieldException ignored) {
                        // Continue with the superclass.
                    } catch (SecurityException denied) {
                        break;
                    }
                }
                if (!result.containsKey(name)) McProvince.LOGGER.warn("Missing Xaero camera field {}", name);
            }
            return java.util.Map.copyOf(result);
        }
    };

    private static double readDouble(Object target, String name) {
        Field field = CAMERA.get(target.getClass()).get(name);
        if (field == null) return 0;
        try {
            return field.getDouble(target);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            return 0;
        }
    }

    private static void renderOverlay(Screen screen, GuiGraphics graphics, int mouseX, int mouseY,
            float tickDelta) {
        if (!isGuiMap(screen)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        Window window = minecraft.getWindow();
        int guiWidth = window.getGuiScaledWidth();
        int guiHeight = window.getGuiScaledHeight();

        double cameraX = readDouble(screen, "cameraX");
        double cameraZ = readDouble(screen, "cameraZ");
        double scale = readDouble(screen, "scale");
        double screenScale = readDouble(screen, "screenScale");

        // Preserve the screen projection and restore the pose after drawing.
        PoseStack pose = graphics.pose();
        pose.pushPose();
        try {
            // afterRender 挂在 Screen.renderWithTooltip 上，跑起来时这一帧 GUI 的顶点
            // 早就提交过了，新加的顶点得自己冲一次才会出现在画面上。
            graphics.flush();
            // 导出地图要用按下按钮那一刻的视角，这里每帧记一份。
            MapExporter.updateCamera(cameraX, cameraZ, scale, screenScale);
            // 用 MouseHandler 的 double 坐标而不是 mouseX/mouseY 这两个 int：
            // 缩放地图时一个 GUI 像素可能顶好几个方块，取整会把画笔的落点钉在粗网格上。
            // 1.21.1 的 MouseHandler 只有窗口像素坐标（xpos/ypos），没有 getScaledXPos，
            // 所以这里按「窗口 → GUI」的缩放比换算；不取整，保住亚像素精度。
            double preciseX = minecraft.mouseHandler.xpos() * guiWidth / (double) window.getScreenWidth();
            double preciseY = minecraft.mouseHandler.ypos() * guiHeight / (double) window.getScreenHeight();
            ProvinceMapOverlay.render(graphics, font, guiWidth, guiHeight, preciseX, preciseY,
                    cameraX, cameraZ, scale, screenScale, window.getWidth(), window.getHeight());
        } finally {
            pose.popPose();
        }
    }

    public static boolean allowMouseClick(Screen screen, double mouseX, double mouseY, int button) {
        if (!isGuiMap(screen)) {
            return true;
        }
        Window window = Minecraft.getInstance().getWindow();
        boolean consumed = ProvinceMapOverlay.onMousePressed(mouseX, mouseY, button,
                window.getGuiScaledWidth(), window.getGuiScaledHeight(),
                readDouble(screen, "cameraX"), readDouble(screen, "cameraZ"), readDouble(screen, "scale"),
                readDouble(screen, "screenScale"), window.getWidth(), window.getHeight());
        // 编辑模式下点到的是画笔，别让 Xaero 顺手把地图拖走。
        return !consumed;
    }

    public static boolean allowMouseRelease(Screen screen, double mouseX, double mouseY, int button) {
        return !ProvinceMapOverlay.onMouseReleased(button);
    }

    public static boolean allowKeyPress(Screen screen, int keyCode, int scanCode, int modifiers) {
        // R：在世界地图上直接开 / 关区划图层，不用绕去设置界面。
        if (ProvinceKeys.toggleProvinces != null && ProvinceKeys.toggleProvinces.matches(keyCode, scanCode)) {
            ProvinceSettings settings = ProvinceSettings.get();
            settings.worldMapEnabled = !settings.worldMapEnabled;
            settings.save();
            return false;
        }
        if (ProvinceKeys.openEditor != null && ProvinceKeys.openEditor.matches(keyCode, scanCode)) {
            ProvinceEditor.toggleActive();
            return false;
        }
        if (ProvinceEditor.isActive() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            ProvinceEditor.setActive(false);
            return false;
        }
        return true;
    }

    /** 键盘原始事件（来自 KeyboardHandler.keyPress 的混入）。返回 true = 这次按键被吃掉。 */
    public static boolean handleRawKey(int keyCode, int scanCode, int modifiers) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null || !isGuiMap(screen)) {
            return false;
        }
        return !allowKeyPress(screen, keyCode, scanCode, modifiers);
    }

    /** 鼠标原始事件（来自 MouseHandler.onPress 的混入）。press=true 是按下，false 是松开。 */
    public static boolean handleRawMouse(int button, boolean press) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = minecraft.screen;
        if (screen == null || !isGuiMap(screen)) {
            return false;
        }
        Window window = minecraft.getWindow();
        double mouseX = minecraft.mouseHandler.xpos() * window.getGuiScaledWidth()
                / (double) window.getScreenWidth();
        double mouseY = minecraft.mouseHandler.ypos() * window.getGuiScaledHeight()
                / (double) window.getScreenHeight();
        return press
                ? !allowMouseClick(screen, mouseX, mouseY, button)
                : !allowMouseRelease(screen, mouseX, mouseY, button);
    }
}
