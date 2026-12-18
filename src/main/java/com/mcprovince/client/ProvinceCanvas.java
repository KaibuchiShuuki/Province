package com.mcprovince.client;

import com.mcprovince.client.render.ProvinceMapOverlay;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Standalone province layer for releases without a matching Xaero world map. */
final class ProvinceCanvas extends Screen {
    private static final boolean STANDALONE = !FabricLoader.getInstance().isModLoaded("xaeroworldmap");
    private double x, z, zoom = 1.0;
    private boolean panning;

    private ProvinceCanvas(double x, double z) {
        super(Component.literal("Province"));
        this.x = x;
        this.z = z;
    }

    static void tick(Minecraft client) {
        if (!STANDALONE || client.player == null || client.screen != null) return;
        if (ProvinceKeys.openEditor.consumeClick()) {
            ProvinceEditor.setActive(true);
            client.setScreen(new ProvinceCanvas(client.player.getX(), client.player.getZ()));
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) {}

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0xff141f29);
        double spacing = 16;
        while (spacing * zoom < 32) spacing *= 2;
        while (spacing * zoom > 96) spacing /= 2;
        for (double u = (width * .5 - x * zoom) % (spacing * zoom); u < width; u += spacing * zoom) {
            g.fill((int)u, 0, (int)u + 1, height, 0xff243542);
        }
        for (double v = (height * .5 - z * zoom) % (spacing * zoom); v < height; v += spacing * zoom) {
            g.fill(0, (int)v, width, (int)v + 1, 0xff243542);
        }
        MapExporter.updateCamera(x, z, zoom, 1);
        ProvinceMapOverlay.render(g, font, width, height, mx, my, x, z, zoom, 1, width, height);
        if (minecraft.player != null) {
            int px = (int)Math.round(width * .5 + (minecraft.player.getX() - x) * zoom);
            int pz = (int)Math.round(height * .5 + (minecraft.player.getZ() - z) * zoom);
            g.fill(px - 2, pz - 2, px + 3, pz + 3, 0xffffcf56);
        }
        String pos = "X " + (int)Math.floor(x + (mx - width * .5) / zoom)
                + "   Z " + (int)Math.floor(z + (my - height * .5) / zoom);
        g.drawString(font, pos, width - font.width(pos) - 5, height - 14, 0xffffffff);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 1) { lastX = mx; lastY = my; panning = true; return true; }
        return ProvinceMapOverlay.onMousePressed(mx, my, button, width, height, x, z, zoom, 1, width, height);
    }
    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 1) { panning = false; return true; }
        return ProvinceMapOverlay.onMouseReleased(button);
    }
    @Override public void mouseMoved(double mx, double my) {
        if (!panning) { lastX = mx; lastY = my; return; }
        x -= (mx - lastX) / zoom;
        z -= (my - lastY) / zoom;
        lastX = mx;
        lastY = my;
    }
    private double lastX, lastY;
    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        double old = zoom;
        zoom = Math.max(.015625, Math.min(32, old * Math.pow(1.25, dy)));
        x += (mx - width * .5) * (1 / old - 1 / zoom);
        z += (my - height * .5) * (1 / old - 1 / zoom);
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        return !ProvinceMapHook.allowKeyPress(this, key, scan, mods) || super.keyPressed(key, scan, mods);
    }
    @Override public void onClose() {
        ProvinceEditor.setActive(false);
        ProvinceClient.data().save();
        super.onClose();
    }
    @Override public boolean isPauseScreen() { return false; }
}
