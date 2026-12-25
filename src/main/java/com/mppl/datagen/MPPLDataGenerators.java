package com.mppl.datagen;

import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.DataGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * 数据生成入口（gradle runData）。
 *
 * 生成内容：方块状态、方块/物品模型、语言文件、方块战利品表、配方（框架，目前为空）。
 */
@EventBusSubscriber(modid = MPPLRegistration.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class MPPLDataGenerators {

    private MPPLDataGenerators() {
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        var output = generator.getPackOutput();
        var existingFileHelper = event.getExistingFileHelper();

        generator.addProvider(event.includeClient(), new MPPLBlockStateProvider(output, existingFileHelper));
        generator.addProvider(event.includeClient(), new MPPLItemModelProvider(output, existingFileHelper));
        generator.addProvider(event.includeClient(), new MPPLLanguageProvider(output, "en_us"));
        generator.addProvider(event.includeClient(), new MPPLLanguageProvider(output, "zh_cn"));

        generator.addProvider(event.includeServer(), new MPPLLootTableProvider(output, event.getLookupProvider()));
        generator.addProvider(event.includeServer(), new MPPLRecipeProvider(output, event.getLookupProvider()));
        generator.addProvider(event.includeServer(), new MPPLModuleRecipeProvider(output));
        generator.addProvider(event.includeServer(), new MPPLNewOreRecipeProvider(output));
        generator.addProvider(event.includeServer(), new MPPLGrindingRecipeProvider(output));
        generator.addProvider(event.includeServer(), new MPPLMysticalAgricultureRecipeProvider(output));
        generator.addProvider(event.includeClient() || event.includeServer(), new MPPLDenseDustDataProvider(output));
    }
}
