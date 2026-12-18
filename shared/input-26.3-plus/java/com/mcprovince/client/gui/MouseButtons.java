package com.mcprovince.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * 鼠标按键编号的唯一判定入口。
 *
 * <p>26.3 起 {@code MouseButtonEvent.button()} 与 {@code MouseButtonInfo.button()} 都改用
 * {@link InputConstants} 的编号（左键 = 1、中键 = 2、右键 = 3），不再是 GLFW 的 0/1/2。
 * 任何界面里写 {@code event.button() != 0} 都会让左键永远匹配不上，点击直接穿到下面的
 * 地图或世界里去——0.2.4 就是这么把 0.2.3 的修复又弄丢的。
 *
 * <p>这里同时认 {@code 0}：那是 GLFW 的左键，留给 26.1.2 / 26.2 那几条线共用同一份源码，
 * 也留给将来某处直接传 GLFW 常量的调用点。判定只写这一处，别在界面里再散落 {@code != 0}。
 */
public final class MouseButtons {
    private MouseButtons() {
    }

    /** 这个编号是不是左键（InputConstants 的 1，或 GLFW 的 0）。 */
    public static boolean isLeft(int button) {
        return button == InputConstants.MOUSE_BUTTON_LEFT || button == 0;
    }

    /** 这次点击是不是左键。 */
    public static boolean isLeft(MouseButtonEvent event) {
        return event != null && isLeft(event.button());
    }
}
