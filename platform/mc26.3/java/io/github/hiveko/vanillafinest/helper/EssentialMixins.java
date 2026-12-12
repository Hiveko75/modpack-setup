package io.github.hiveko.vanillafinest.helper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

/**
 * Adds vanilla-finest-helper.essential.mixins.json (Essential's screenshot folder) once Essential is in the game.
 * Essential's loader puts the mod and its jar in place in its own preLaunch entrypoint, after Mixin has read the
 * mixin configs, so a config naming Essential's classes from the start never finds them. This entrypoint runs
 * after Essential's (preLaunch entrypoints run in mod order) and, as Essential's loader does for its own configs,
 * asks the mixin processor to read the new config at once.
 */
public class EssentialMixins implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        FabricLoader loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("essential-container") || loader.isModLoaded("screenshotgallery")) return;
        if (!loader.isModLoaded("essential")) {
            VanillaFinestHelper.LOGGER.warn("Essential screenshot folder: Essential was not set up yet when this ran");
            return;
        }
        try {
            Mixins.addConfiguration("vanilla-finest-helper.essential.mixins.json");
            Object transformer = MixinEnvironment.getDefaultEnvironment().getActiveTransformer();
            Field processorField = transformer.getClass().getDeclaredField("processor");
            processorField.setAccessible(true);
            Object processor = processorField.get(transformer);
            Method select = processor.getClass().getDeclaredMethod("select", MixinEnvironment.class);
            select.setAccessible(true);
            select.invoke(processor, MixinEnvironment.getDefaultEnvironment());
            VanillaFinestHelper.LOGGER.info("Essential screenshot folder: hook added");
        } catch (ReflectiveOperationException | RuntimeException e) {
            VanillaFinestHelper.LOGGER.warn("Essential screenshot folder: hook not added ({})", e.toString());
        }
    }
}
