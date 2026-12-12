package com.protoano.manila.client;

import com.protoano.manila.api.ManilaExtension;
import com.protoano.manila.api.ManilaRegistry;
import com.protoano.manila.config.LayoutStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class ManilaClient implements ClientModInitializer {
    public static final ManilaRegistry REGISTRY = new ManilaRegistry();
    public static final LayoutStore STORE = new LayoutStore(FabricLoader.getInstance().getConfigDir().resolve("manila"));

    @Override
    public void onInitializeClient() {
        STORE.reload();
        for (ManilaExtension extension : FabricLoader.getInstance().getEntrypoints("manila", ManilaExtension.class)) {
            extension.register(REGISTRY);
        }
    }
}
