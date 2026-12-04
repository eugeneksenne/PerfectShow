package com.wonderful.ishow.studio

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.wonderful.ishow.R

enum class MakeupCategory(val label: String) {
    LOOKS("Looks"),
    TONE("Tone"),
    LIPS("Lips"),
    EYESHADOW("Shadow"),
    EYELINER("Liner"),
    LASHES("Lashes"),
    BROWS("Brows"),
    BLUSH("Blush"),
    SCULPT("Contour"),
    HIGHLIGHT("Glow"),
    SKIN("Skin"),
    RESHAPE("Reshape"),
    LENSES("Lenses")
}

enum class LipFinish(val label: String) {
    MATTE("Velvet Matte"),
    SATIN("Satin Cream"),
    GLOSS("Mirror Gloss"),
    OMBRE("Ombré Blur"),
    METALLIC("Metallic Foil")
}

enum class EyeShadowStyle(val label: String) {
    SOFT_WASH("Soft Wash"),
    HALO_SHIMMER("Halo Glow"),
    CUT_CREASE("Cut Crease"),
    SMOKY_GRADIENT("Smoky Depth"),
    GRAPHIC_FOIL("Editorial Foil")
}

enum class EyelinerStyle(val label: String) {
    CLASSIC_WING("Classic Wing"),
    CAT_EYE("Feline Cat"),
    PUPPY_SOFT("Soft Tightline"),
    DOUBLE_WING("Editorial Double")
}

enum class BlushPlacement(val label: String) {
    APPLE("Apple Cheek"),
    DRAPING("Lifted Drape"),
    SUNKISSED_W("Sunkissed W"),
    SCULPTED("Editorial Sweep")
}

enum class StudioLighting(val label: String, val tintColor: Color) {
    NATURAL("Daylight", Color(0xFFFFFAF5)),
    GOLDEN_HOUR("Golden Hour", Color(0xFFFFC98B)),
    RING_LIGHT("Ring Studio", Color(0xFFFFFFFF)),
    COOL_EDITORIAL("Cool Flash", Color(0xFFD9ECFF))
}

data class ShadeSwatch(
    val name: String,
    val color: Color,
    val secondaryColor: Color? = null
)

data class EyeShadowPalette(
    val name: String,
    val lidColor: Color,
    val creaseColor: Color,
    val shimmerColor: Color
)

data class LensOption(
    val name: String,
    @DrawableRes val thumbRes: Int,
    @DrawableRes val textureRes: Int,
    val accentColor: Color
)

data class LashStyleOption(
    val name: String,
    @DrawableRes val maskRes: Int,
    @DrawableRes val thumbRes: Int
)

data class BrowStyleOption(
    val name: String,
    @DrawableRes val maskRes: Int,
    @DrawableRes val thumbRes: Int
)

data class StudioModel(
    val id: String,
    val name: String,
    val undertone: String,
    @DrawableRes val drawableRes: Int
)

data class MakeupConfig(
    // Complexion & Tone Match
    val foundationEnabled: Boolean = false,
    val foundationColor: Color = Color(0xFFD6AE92),
    val foundationIntensity: Float = 0.36f,
    val concealerColor: Color = Color(0xFFEAD0BC),
    val concealerIntensity: Float = 0.0f,
    val studioLighting: StudioLighting = StudioLighting.NATURAL,

    // Lips
    val lipEnabled: Boolean = false,
    val lipColor: Color = Color(0xFFB8324F),
    val lipOmbreInnerColor: Color = Color(0xFF7D1128),
    val lipIntensity: Float = 0.68f,
    val lipFinish: LipFinish = LipFinish.SATIN,
    val lipShadeName: String = "Rosewood Silk",
    val lipLinerEnabled: Boolean = false,
    val lipLinerColor: Color = Color(0xFF7A2234),
    val lipLinerIntensity: Float = 0.58f,

    // Eyeshadow
    val shadowEnabled: Boolean = false,
    val shadowLidColor: Color = Color(0xFFD6A48E),
    val shadowCreaseColor: Color = Color(0xFF7A483E),
    val shadowShimmerColor: Color = Color(0xFFF6DFCA),
    val shadowIntensity: Float = 0.62f,
    val shadowGlitter: Float = 0.0f,
    val shadowStyle: EyeShadowStyle = EyeShadowStyle.HALO_SHIMMER,
    val shadowPaletteName: String = "Cashmere Dusk",

    // Eyeliner
    val linerEnabled: Boolean = false,
    val linerColor: Color = Color(0xFF191417),
    val linerIntensity: Float = 0.85f,
    val linerThickness: Float = 1.0f,
    val linerStyle: EyelinerStyle = EyelinerStyle.CLASSIC_WING,

    // Eyelashes
    val lashesEnabled: Boolean = false,
    val lashStyleIndex: Int = 1,
    val lashIntensity: Float = 0.70f,
    val lowerLashIntensity: Float = 0.0f,

    // Eyebrows
    val browsEnabled: Boolean = false,
    val browColor: Color = Color(0xFF3E2A22),
    val browStyleIndex: Int = 2,
    val browIntensity: Float = 0.45f,

    // Blush
    val blushEnabled: Boolean = false,
    val blushColor: Color = Color(0xFFE07582),
    val blushIntensity: Float = 0.48f,
    val blushPlacement: BlushPlacement = BlushPlacement.DRAPING,
    val blushShadeName: String = "Petal Flush",

    // Contour & Bronzer
    val contourEnabled: Boolean = false,
    val contourColor: Color = Color(0xFF6A4535),
    val contourIntensity: Float = 0.42f,

    // Highlighter
    val highlightEnabled: Boolean = false,
    val highlightColor: Color = Color(0xFFFFEBD6),
    val highlightIntensity: Float = 0.55f,

    // Skin Retouch & Artistry
    val skinSmooth: Float = 0.0f,
    val skinBrighten: Float = 0.0f,
    val teethWhiten: Float = 0.0f,
    val frecklesIntensity: Float = 0.0f,

    // 3D Face Reshape (Photo Studio)
    val sculpt: SculptConfig = SculptConfig(),

    // Contact Lenses
    val lensEnabled: Boolean = false,
    val lensIndex: Int = 0,
    val lensIntensity: Float = 0.65f,

    // Active Look Tag
    val activeLookName: String = "Custom"
) {
    fun hasAnyMakeup(): Boolean =
        foundationEnabled || concealerIntensity > 0.01f ||
            studioLighting != StudioLighting.NATURAL ||
            lipEnabled || lipLinerEnabled ||
            shadowEnabled || linerEnabled ||
            lashesEnabled || lowerLashIntensity > 0.01f ||
            browsEnabled || blushEnabled ||
            contourEnabled || highlightEnabled || lensEnabled ||
            skinSmooth > 0.01f || skinBrighten > 0.01f ||
            teethWhiten > 0.01f || frecklesIntensity > 0.01f ||
            sculpt.isActive()
}

data class CuratedLook(
    val id: String,
    val name: String,
    val subtitle: String,
    val accentColor: Color,
    val config: MakeupConfig
)

object MakeupCatalog {

    val studioModels = listOf(
        StudioModel("aria", "Aria", "Warm Olive", R.drawable.img_model_aria_1796403568115),
        StudioModel("maya", "Maya", "Deep Rich", R.drawable.img_model_maya_1796403568281),
        StudioModel("lin", "Lin", "Cool Porcelain", R.drawable.img_model_lin_1796403568037),
        StudioModel("zara", "Zara", "Golden Neutral", R.drawable.img_model_zara_1796403568718)
    )

    val foundationShades = listOf(
        ShadeSwatch("Porcelain Ivory", Color(0xFFF1D8CA)),
        ShadeSwatch("Rosy Fair", Color(0xFFE7C5B5)),
        ShadeSwatch("Warm Sand", Color(0xFFDAB092)),
        ShadeSwatch("Golden Olive", Color(0xFFC99D79)),
        ShadeSwatch("Caramel Tan", Color(0xFFB37E5B)),
        ShadeSwatch("Rich Cocoa", Color(0xFF8C5A3E)),
        ShadeSwatch("Deep Espresso", Color(0xFF623B29))
    )

    val lipShades = listOf(
        ShadeSwatch("Bare Satin", Color(0xFFC88B83), Color(0xFFA05B54)),
        ShadeSwatch("Rosewood Silk", Color(0xFFB85468), Color(0xFF83273A)),
        ShadeSwatch("Parisian Ruby", Color(0xFFB71C32), Color(0xFF700818)),
        ShadeSwatch("Terracotta", Color(0xFFB8523B), Color(0xFF7E2B19)),
        ShadeSwatch("Cherry Crush", Color(0xFFD42C52), Color(0xFF820B2A)),
        ShadeSwatch("Velvet Berry", Color(0xFF7B2143), Color(0xFF470B23)),
        ShadeSwatch("Peony Petal", Color(0xFFE06D86), Color(0xFFB43F5A)),
        ShadeSwatch("Spiced Mocha", Color(0xFF824A40), Color(0xFF51241C)),
        ShadeSwatch("Coral Nectar", Color(0xFFE46152), Color(0xFFB63526)),
        ShadeSwatch("Midnight Plum", Color(0xFF53182E), Color(0xFF2B0615))
    )

    val eyeShadowPalettes = listOf(
        EyeShadowPalette("Cashmere Dusk", Color(0xFFD6A48E), Color(0xFF7A483E), Color(0xFFF6DFCA)),
        EyeShadowPalette("Champagne Bronze", Color(0xFFC89B6E), Color(0xFF63402A), Color(0xFFFFE8BE)),
        EyeShadowPalette("Rose Quartz", Color(0xFFDF9AA6), Color(0xFF8D4759), Color(0xFFFFDCE6)),
        EyeShadowPalette("Espresso Smoke", Color(0xFF8A6B5C), Color(0xFF2E2220), Color(0xFFDABBA6)),
        EyeShadowPalette("Amethyst Haze", Color(0xFFA47BA8), Color(0xFF4F2E5C), Color(0xFFEAD4F2)),
        EyeShadowPalette("Peach Sorbet", Color(0xFFEFA588), Color(0xFFB45E4A), Color(0xFFFFE4CF))
    )

    val linerShades = listOf(
        ShadeSwatch("Obsidian Ink", Color(0xFF151215)),
        ShadeSwatch("Espresso", Color(0xFF3E271E)),
        ShadeSwatch("Midnight Navy", Color(0xFF1A2542)),
        ShadeSwatch("Burgundy Kohl", Color(0xFF5A1D2C)),
        ShadeSwatch("Emerald Noir", Color(0xFF173D35)),
        ShadeSwatch("Champagne Gold", Color(0xFFD1A96E))
    )

    val browShades = listOf(
        ShadeSwatch("Soft Charcoal", Color(0xFF2B282A)),
        ShadeSwatch("Dark Espresso", Color(0xFF3E2A22)),
        ShadeSwatch("Warm Brunette", Color(0xFF5A3D2E)),
        ShadeSwatch("Ash Taupe", Color(0xFF7A6A5E)),
        ShadeSwatch("Auburn", Color(0xFF7D432E))
    )

    val blushShades = listOf(
        ShadeSwatch("Petal Flush", Color(0xFFE07582)),
        ShadeSwatch("Apricot Glow", Color(0xFFE8866B)),
        ShadeSwatch("Hibiscus Pop", Color(0xFFD94A70)),
        ShadeSwatch("Terracotta Sun", Color(0xFFC66B54)),
        ShadeSwatch("Berry Wine", Color(0xFFA03D5D)),
        ShadeSwatch("Soft Lilac", Color(0xFFC57CA8))
    )

    val contourShades = listOf(
        ShadeSwatch("Cool Taupe", Color(0xFF7D655A)),
        ShadeSwatch("Warm Bronze", Color(0xFF7A503B)),
        ShadeSwatch("Deep Cocoa", Color(0xFF543326)),
        ShadeSwatch("Sunlit Honey", Color(0xFF916448))
    )

    val highlightShades = listOf(
        ShadeSwatch("Pearl Mist", Color(0xFFFFF4EA)),
        ShadeSwatch("Champagne Dew", Color(0xFFFFE4BE)),
        ShadeSwatch("Rose Gold", Color(0xFFFFD4D8)),
        ShadeSwatch("Bronze Beam", Color(0xFFF3C697))
    )

    val lashStyles = listOf(
        LashStyleOption("Natural Wispy", R.drawable.eye_lash_00, R.drawable.thumb_eye_lash_00),
        LashStyleOption("Silk Flutter", R.drawable.eye_lash_01, R.drawable.thumb_eye_lash_01),
        LashStyleOption("Feline Wing", R.drawable.eye_lash_02, R.drawable.thumb_eye_lash_02),
        LashStyleOption("Doll Lash", R.drawable.eye_lash_04, R.drawable.thumb_eye_lash_04),
        LashStyleOption("Velvet Volume", R.drawable.eye_lash_06, R.drawable.thumb_eye_lash_06),
        LashStyleOption("Runway Drama", R.drawable.eye_lash_08, R.drawable.thumb_eye_lash_08)
    )

    val browStyles = listOf(
        BrowStyleOption("Natural Arch", R.drawable.eye_brow_mask_00, R.drawable.thumb_eye_brow_00),
        BrowStyleOption("Soft Taper", R.drawable.eye_brow_mask_03, R.drawable.thumb_eye_brow_03),
        BrowStyleOption("Sculpted", R.drawable.eye_brow_mask_07, R.drawable.thumb_eye_brow_07),
        BrowStyleOption("Feathered", R.drawable.eye_brow_mask_12, R.drawable.thumb_eye_brow_12),
        BrowStyleOption("High Arch", R.drawable.eye_brow_mask_18, R.drawable.thumb_eye_brow_18)
    )

    val lensOptions = listOf(
        LensOption("Honey Hazel", R.drawable.thumb_iris_00, R.drawable.iris_000, Color(0xFFB58646)),
        LensOption("Ocean Mist", R.drawable.thumb_iris_01, R.drawable.iris_010, Color(0xFF4D89A8)),
        LensOption("Emerald Jade", R.drawable.thumb_iris_02, R.drawable.iris_020, Color(0xFF3E8B6E)),
        LensOption("Violet Dusk", R.drawable.thumb_iris_03, R.drawable.iris_030, Color(0xFF7D5C9E)),
        LensOption("Silver Ice", R.drawable.thumb_iris_04, R.drawable.iris_040, Color(0xFF8EA1B2)),
        LensOption("Amber Glow", R.drawable.thumb_iris_05, R.drawable.iris_050, Color(0xFFC47A35)),
        LensOption("Sapphire", R.drawable.thumb_iris_06, R.drawable.iris_060, Color(0xFF2D5CA8)),
        LensOption("Smoky Gray", R.drawable.thumb_iris_07, R.drawable.iris_070, Color(0xFF6B737D))
    )

    val curatedLooks = listOf(
        CuratedLook(
            id = "bare",
            name = "Bare Skin",
            subtitle = "Reset all layers",
            accentColor = Color(0xFF7F7378),
            config = MakeupConfig(activeLookName = "Bare Skin")
        ),
        CuratedLook(
            id = "quiet_luxury",
            name = "Quiet Luxury",
            subtitle = "Rosewood satin & soft drape",
            accentColor = Color(0xFFC88B83),
            config = MakeupConfig(
                concealerIntensity = 0.28f,
                studioLighting = StudioLighting.RING_LIGHT,
                lipEnabled = true,
                lipColor = Color(0xFFB85468),
                lipOmbreInnerColor = Color(0xFF83273A),
                lipIntensity = 0.56f,
                lipFinish = LipFinish.SATIN,
                lipShadeName = "Rosewood Silk",
                shadowEnabled = true,
                shadowLidColor = Color(0xFFD6A48E),
                shadowCreaseColor = Color(0xFF7A483E),
                shadowShimmerColor = Color(0xFFF6DFCA),
                shadowIntensity = 0.48f,
                shadowStyle = EyeShadowStyle.SOFT_WASH,
                linerEnabled = true,
                linerColor = Color(0xFF3E271E),
                linerIntensity = 0.65f,
                linerThickness = 0.78f,
                linerStyle = EyelinerStyle.PUPPY_SOFT,
                browsEnabled = true,
                browColor = Color(0xFF5A3D2E),
                browIntensity = 0.35f,
                blushEnabled = true,
                blushColor = Color(0xFFE07582),
                blushIntensity = 0.42f,
                blushPlacement = BlushPlacement.DRAPING,
                contourEnabled = true,
                contourColor = Color(0xFF7A503B),
                contourIntensity = 0.32f,
                highlightEnabled = true,
                highlightColor = Color(0xFFFFE4BE),
                highlightIntensity = 0.45f,
                skinSmooth = 0.35f,
                skinBrighten = 0.15f,
                activeLookName = "Quiet Luxury"
            )
        ),
        CuratedLook(
            id = "parisian_red",
            name = "Parisian Red",
            subtitle = "Velvet crimson & cat-eye",
            accentColor = Color(0xFFB71C32),
            config = MakeupConfig(
                concealerIntensity = 0.34f,
                studioLighting = StudioLighting.RING_LIGHT,
                lipEnabled = true,
                lipLinerEnabled = true,
                lipLinerColor = Color(0xFF6B0917),
                lipLinerIntensity = 0.68f,
                lipColor = Color(0xFFB71C32),
                lipOmbreInnerColor = Color(0xFF700818),
                lipIntensity = 0.82f,
                lipFinish = LipFinish.MATTE,
                lipShadeName = "Parisian Ruby",
                shadowEnabled = true,
                shadowLidColor = Color(0xFFEAD1BE),
                shadowCreaseColor = Color(0xFF8C6B5B),
                shadowShimmerColor = Color(0xFFFFF0DD),
                shadowIntensity = 0.42f,
                shadowStyle = EyeShadowStyle.SOFT_WASH,
                linerEnabled = true,
                linerColor = Color(0xFF151215),
                linerIntensity = 0.92f,
                linerThickness = 1.15f,
                linerStyle = EyelinerStyle.CAT_EYE,
                lashesEnabled = true,
                lashStyleIndex = 2,
                lashIntensity = 0.72f,
                browsEnabled = true,
                browColor = Color(0xFF3E2A22),
                browIntensity = 0.45f,
                blushEnabled = true,
                blushColor = Color(0xFFE07582),
                blushIntensity = 0.34f,
                blushPlacement = BlushPlacement.APPLE,
                skinSmooth = 0.40f,
                teethWhiten = 0.35f,
                activeLookName = "Parisian Red"
            )
        ),
        CuratedLook(
            id = "seoul_glass",
            name = "Seoul Glass",
            subtitle = "Ombré cherry & micro-sparkle",
            accentColor = Color(0xFFD42C52),
            config = MakeupConfig(
                concealerIntensity = 0.38f,
                studioLighting = StudioLighting.RING_LIGHT,
                lipEnabled = true,
                lipColor = Color(0xFFE06D86),
                lipOmbreInnerColor = Color(0xFFD42C52),
                lipIntensity = 0.76f,
                lipFinish = LipFinish.OMBRE,
                lipShadeName = "Cherry Crush",
                shadowEnabled = true,
                shadowLidColor = Color(0xFFEFA588),
                shadowCreaseColor = Color(0xFFB45E4A),
                shadowShimmerColor = Color(0xFFFFE4CF),
                shadowIntensity = 0.54f,
                shadowGlitter = 0.52f,
                shadowStyle = EyeShadowStyle.HALO_SHIMMER,
                linerEnabled = true,
                linerColor = Color(0xFF3E271E),
                linerIntensity = 0.70f,
                linerThickness = 0.85f,
                linerStyle = EyelinerStyle.PUPPY_SOFT,
                lashesEnabled = true,
                lashStyleIndex = 0,
                lashIntensity = 0.55f,
                blushEnabled = true,
                blushColor = Color(0xFFE8866B),
                blushIntensity = 0.52f,
                blushPlacement = BlushPlacement.SUNKISSED_W,
                highlightEnabled = true,
                highlightColor = Color(0xFFFFF4EA),
                highlightIntensity = 0.68f,
                skinSmooth = 0.50f,
                skinBrighten = 0.25f,
                activeLookName = "Seoul Glass"
            )
        ),
        CuratedLook(
            id = "espresso_glam",
            name = "Espresso Glam",
            subtitle = "Smoky bronze & sculpted glow",
            accentColor = Color(0xFF824A40),
            config = MakeupConfig(
                concealerIntensity = 0.35f,
                studioLighting = StudioLighting.GOLDEN_HOUR,
                lipEnabled = true,
                lipLinerEnabled = true,
                lipLinerColor = Color(0xFF471F18),
                lipLinerIntensity = 0.65f,
                lipColor = Color(0xFF824A40),
                lipOmbreInnerColor = Color(0xFF51241C),
                lipIntensity = 0.72f,
                lipFinish = LipFinish.GLOSS,
                lipShadeName = "Spiced Mocha",
                shadowEnabled = true,
                shadowLidColor = Color(0xFF8A6B5C),
                shadowCreaseColor = Color(0xFF2E2220),
                shadowShimmerColor = Color(0xFFDABBA6),
                shadowIntensity = 0.78f,
                shadowGlitter = 0.38f,
                shadowStyle = EyeShadowStyle.SMOKY_GRADIENT,
                linerEnabled = true,
                linerColor = Color(0xFF151215),
                linerIntensity = 0.90f,
                linerThickness = 1.25f,
                linerStyle = EyelinerStyle.DOUBLE_WING,
                lashesEnabled = true,
                lashStyleIndex = 4,
                lashIntensity = 0.85f,
                lowerLashIntensity = 0.42f,
                browsEnabled = true,
                browColor = Color(0xFF2B282A),
                browIntensity = 0.55f,
                blushEnabled = true,
                blushColor = Color(0xFFC66B54),
                blushIntensity = 0.44f,
                blushPlacement = BlushPlacement.SCULPTED,
                contourEnabled = true,
                contourColor = Color(0xFF543326),
                contourIntensity = 0.56f,
                highlightEnabled = true,
                highlightColor = Color(0xFFF3C697),
                highlightIntensity = 0.65f,
                skinSmooth = 0.35f,
                activeLookName = "Espresso Glam"
            )
        ),
        CuratedLook(
            id = "sunkissed_freckle",
            name = "Golden Sun",
            subtitle = "Faux freckles & terracotta gloss",
            accentColor = Color(0xFFE46152),
            config = MakeupConfig(
                studioLighting = StudioLighting.GOLDEN_HOUR,
                lipEnabled = true,
                lipColor = Color(0xFFE46152),
                lipOmbreInnerColor = Color(0xFFB63526),
                lipIntensity = 0.64f,
                lipFinish = LipFinish.GLOSS,
                lipShadeName = "Coral Nectar",
                shadowEnabled = true,
                shadowLidColor = Color(0xFFC89B6E),
                shadowCreaseColor = Color(0xFF63402A),
                shadowShimmerColor = Color(0xFFFFE8BE),
                shadowIntensity = 0.52f,
                shadowStyle = EyeShadowStyle.HALO_SHIMMER,
                blushEnabled = true,
                blushColor = Color(0xFFE8866B),
                blushIntensity = 0.58f,
                blushPlacement = BlushPlacement.SUNKISSED_W,
                blushShadeName = "Apricot Glow",
                highlightEnabled = true,
                highlightColor = Color(0xFFF3C697),
                highlightIntensity = 0.62f,
                frecklesIntensity = 0.68f,
                skinSmooth = 0.25f,
                activeLookName = "Golden Sun"
            )
        ),
        CuratedLook(
            id = "velvet_berry",
            name = "Velvet Berry",
            subtitle = "Plum wine & editorial foil",
            accentColor = Color(0xFF7B2143),
            config = MakeupConfig(
                concealerIntensity = 0.32f,
                studioLighting = StudioLighting.COOL_EDITORIAL,
                lipEnabled = true,
                lipLinerEnabled = true,
                lipLinerColor = Color(0xFF3E0A20),
                lipLinerIntensity = 0.62f,
                lipColor = Color(0xFF7B2143),
                lipOmbreInnerColor = Color(0xFF470B23),
                lipIntensity = 0.80f,
                lipFinish = LipFinish.METALLIC,
                lipShadeName = "Velvet Berry",
                shadowEnabled = true,
                shadowLidColor = Color(0xFFDF9AA6),
                shadowCreaseColor = Color(0xFF8D4759),
                shadowShimmerColor = Color(0xFFFFDCE6),
                shadowIntensity = 0.68f,
                shadowGlitter = 0.65f,
                shadowStyle = EyeShadowStyle.GRAPHIC_FOIL,
                linerEnabled = true,
                linerColor = Color(0xFF5A1D2C),
                linerIntensity = 0.82f,
                linerThickness = 1.0f,
                linerStyle = EyelinerStyle.CLASSIC_WING,
                lashesEnabled = true,
                lashStyleIndex = 3,
                lashIntensity = 0.72f,
                blushEnabled = true,
                blushColor = Color(0xFFA03D5D),
                blushIntensity = 0.42f,
                blushPlacement = BlushPlacement.DRAPING,
                highlightEnabled = true,
                highlightColor = Color(0xFFFFD4D8),
                highlightIntensity = 0.56f,
                skinSmooth = 0.35f,
                teethWhiten = 0.30f,
                activeLookName = "Velvet Berry"
            )
        )
    )
}
