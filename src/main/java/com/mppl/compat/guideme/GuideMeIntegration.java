package com.mppl.compat.guideme;

import guideme.Guide;

/** 仅在 GuideME 已安装时由 {@link GuideCompat} 反射加载。 */
public final class GuideMeIntegration {

    private GuideMeIntegration() {
    }

    public static void register() {
        Guide.builder(GuideCompat.GUIDE_ID)
                .folder("guide")
                .startPage(GuideCompat.START_PAGE)
                .build();
    }
}
