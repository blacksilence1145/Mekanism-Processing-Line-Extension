package com.mppl.compat.mysticalagriculture;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropTextures;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import com.blakebr0.mysticalagriculture.api.crop.CropType;
import com.blakebr0.mysticalagriculture.api.lib.LazyIngredient;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 可选的 Mystical Agriculture 联动：把砂叶注册为资源作物，由 MA 自动注册
 * {@code mysticalagriculture:sandleaf_crop / sandleaf_essence / sandleaf_seeds}。
 *
 * <p>本类只由 MA 的插件扫描器加载；MA 未安装时不会被其他类引用。种子配方材料使用
 * {@code c:dusts/sandleaf}，与砂叶粉标签对齐。</p>
 */
@MysticalAgriculturePlugin
public final class MPPLMysticalAgriculturePlugin implements IMysticalAgriculturePlugin {

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "sandleaf");
        Crop crop = new Crop(id, CropTier.TWO, CropType.RESOURCE,
                CropTextures.DUST_CROP_TEXTURES, 0xC9A86A,
                LazyIngredient.tag("c:dusts/sandleaf"));
        crop.setDisplayName(Component.translatable("crop." + MPPLRegistration.MODID + ".sandleaf"));
        registry.register(crop);

        ResourceLocation tungstenId = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "tungsten");
        Crop tungsten = new Crop(tungstenId, CropTier.FOUR, CropType.RESOURCE,
                CropTextures.INGOT_CROP_TEXTURES, 0x5F5557,
                LazyIngredient.tag("c:ingots/tungsten"));
        tungsten.setDisplayName(Component.translatable("crop." + MPPLRegistration.MODID + ".tungsten"));
        registry.register(tungsten);
    }
}
