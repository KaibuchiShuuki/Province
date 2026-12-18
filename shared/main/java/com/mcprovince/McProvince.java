package com.mcprovince;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class McProvince implements ClientModInitializer {
    public static final String MOD_ID = "mc-province";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        // 本模组是纯客户端模组（fabric.mod.json 里 environment = client），
        // 所以这里可以直接引用客户端专用类。
        // 玩家自己加的级别名要在任何界面能打开之前读进来。
        com.mcprovince.core.AdminLevels.load();
        com.mcprovince.client.ProvinceClient.init();
        if (ProvinceSelfTest.isEnabled()) {
            ProvinceSelfTest.run(LOGGER);
        }
    }
}
