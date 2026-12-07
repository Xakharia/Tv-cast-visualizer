package com.example.model

import androidx.compose.runtime.Immutable

enum class VisualizerCategory(val label: String) {
    SPECTRUM("Spectrum"),
    RADIAL("Radial & Halo"),
    WAVEFORM("Waveform"),
    PARTICLES("Particles"),
    GEOMETRIC("Geometric"),
    PSYCHEDELIC("Psychedelic"),
    RETRO("Retro 2000s")
}

enum class VisualizerStyle(
    val index: Int,
    val title: String,
    val category: VisualizerCategory,
    val description: String
) {
    CLASSIC_BARS(0, "Classic Spectrum", VisualizerCategory.SPECTRUM, "64-band segmented LED bars with peak hold"),
    MIRROR_SPECTRUM(1, "Mirror Horizon", VisualizerCategory.SPECTRUM, "Symmetrical center-axis spectrum with glow"),
    LIQUID_CONTOUR(2, "Liquid Contour", VisualizerCategory.SPECTRUM, "Smooth cubic-bezier frequency curve"),
    CIRCULAR_SPECTRUM(3, "Circular Ring", VisualizerCategory.RADIAL, "360-degree radial spectrum bars"),
    DUAL_RING(4, "Dual Counter-Ring", VisualizerCategory.RADIAL, "Inner bass ring and outer treble corona"),
    RADIAL_SUNBURST(5, "Radial Sunburst", VisualizerCategory.RADIAL, "Beat-reactive star rays and energy core"),
    OSCILLOSCOPE(6, "Neon Oscilloscope", VisualizerCategory.WAVEFORM, "Crisp multi-trace time-domain scope"),
    RIBBON_FLOW(7, "Harmonic Ribbons", VisualizerCategory.WAVEFORM, "Layered sine-modulated silk waves"),
    TERRAIN_GRID(8, "Synthwave Terrain", VisualizerCategory.WAVEFORM, "3D perspective horizon grid wave"),
    PARTICLE_CONSTELLATION(9, "Constellation", VisualizerCategory.PARTICLES, "Connected nodes reacting to beat transients"),
    STARFIELD_WARP(10, "Starfield Warp", VisualizerCategory.PARTICLES, "Depth-accelerated star particles on bass hits"),
    EMBER_VORTEX(11, "Ember Vortex", VisualizerCategory.PARTICLES, "Swirling orbital particles driven by mids"),
    SACRED_MANDALA(12, "Sacred Mandala", VisualizerCategory.GEOMETRIC, "Rotating polygonal harmonic lattice"),
    KALEIDOSCOPE(13, "Prism Kaleidoscope", VisualizerCategory.GEOMETRIC, "Symmetric crystalline shards pulsing to audio"),
    HEX_MATRIX(14, "Hexagon Matrix", VisualizerCategory.GEOMETRIC, "Honeycomb audio-reactive cell grid"),
    PSYCHEDELIC_PLASMA(15, "Chroma Plasma", VisualizerCategory.PSYCHEDELIC, "Organic interference rings and hue shifts"),
    LAVA_AURORA(16, "Lava Aurora", VisualizerCategory.PSYCHEDELIC, "Fluid morphing chromatic energy fields"),
    HYPNO_TUNNEL(17, "Hypno Tunnel", VisualizerCategory.PSYCHEDELIC, "Warped concentric depth rings zooming on beat"),
    WINAMP_PEAK(18, "2000s Peak Meter", VisualizerCategory.RETRO, "Retro green-amber-red segmented VU analyzer"),
    CRT_PHOSPHOR(19, "CRT Phosphor XY", VisualizerCategory.RETRO, "Vintage Lissajous phase & scanline scope"),
    PIXEL_MATRIX(20, "Dot Matrix VU", VisualizerCategory.RETRO, "Retro 16x12 hardware LED matrix display"),
    SOLAR_HALO(21, "Solar Halo", VisualizerCategory.RADIAL, "Luminous breathing aura expanding on bass"),
    ORBITAL_GYRO(22, "Orbital Gyro", VisualizerCategory.RADIAL, "Tilted 3D gyroscopic rings per frequency band"),
    AUTO_MINIMAL(23, "Auto Horizon", VisualizerCategory.RADIAL, "Low-distraction automotive pulse & horizon"),
    STEREO_LED_VERTICAL(24, "Stereo LED (Vertical)", VisualizerCategory.RETRO, "Vertical stereo blue LED meter with top 2 red peak LEDs"),
    STEREO_LED_HORIZONTAL(25, "Stereo LED (Horizontal)", VisualizerCategory.RETRO, "Horizontal stereo blue LED meter with top 2 red peak LEDs"),
    ANALOG_STEREO_VU(26, "Analog Stereo VU", VisualizerCategory.RETRO, "Warm backlit twin analog level meters with swinging needles"),
    VFD_STEREO_VU(27, "Cyan VFD Stereo VU", VisualizerCategory.RETRO, "Cyan & red backlit VFD stereo VU meters (stacked in portrait, side-by-side in landscape)"),
    GOLD_WATTS_VU(28, "Warm Watts Stereo VU", VisualizerCategory.RETRO, "Vintage golden-amber WATTS/dB stereo meters (stacked in portrait, side-by-side in landscape)")
}

enum class VisualizerColorScheme(val label: String) {
    ALBUM_ART("Song Artwork"),
    CYBER_CYAN("Cyber Cyan"),
    NEON_VIOLET("Neon Violet"),
    SUNSET_EMBER("Sunset Ember"),
    EMERALD_MATRIX("Emerald Matrix"),
    RAINBOW_PRISM("Rainbow Prism"),
    MONOCHROME_ICE("Monochrome Ice")
}

enum class AppThemeStyle(val label: String, val subtitle: String) {
    DARK_STUDIO("Dark Studio", "Deep obsidian surface & luminous accents"),
    PURE_OLED("Pure Black OLED", "True #000000 black for zero glow bleed"),
    GLASS("Glassmorphic", "Translucent frosted panels & hairline light"),
    SKEUOMORPHIC("Hardware Rack", "Metallic bezels & recessed DSP meters"),
    FLAT_MINIMAL("Flat Contrast", "Crisp matte automotive high-legibility UI")
}

enum class CarScreenPreset(
    val label: String,
    val aspectRatio: Float?,
    val widthDpLabel: String
) {
    DEVICE_NATIVE("Device Native", null, "Adaptive"),
    AA_STANDARD("AA Standard (800×480)", 800f / 480f, "5:3 Car"),
    AA_HD("AA HD (1280×720)", 1280f / 720f, "16:9 Car"),
    AA_ULTRAWIDE("AA Ultrawide (1920×720)", 1920f / 720f, "8:3 Wide"),
    AA_PORTRAIT("AA Portrait Split (720×1080)", 720f / 1080f, "2:3 Portrait")
}

enum class LyricFontSize(
    val label: String,
    val listActiveSp: Float,
    val listInactiveSp: Float,
    val fullscreenActiveSp: Float,
    val fullscreenInactiveSp: Float,
    val overlaySp: Float
) {
    NORMAL("Normal", 20f, 15f, 26f, 18f, 16f),
    BIG("Big", 26f, 19f, 32f, 22f, 21f),
    VERY_BIG("Very Big", 32f, 23f, 38f, 26f, 26f);

    fun next(): LyricFontSize = entries[(ordinal + 1) % entries.size]
}

enum class LyricTransitionEffect(val label: String) {
    NORMAL("Normal"),
    FADE("Fade"),
    SLIDE_RTL("Slide Right-to-Left"),
    FLOW("Flow");

    fun next(): LyricTransitionEffect = entries[(ordinal + 1) % entries.size]
}

enum class BigLyricAnimation(val label: String) {
    FADE("Fade"),
    EXPLOSION("Explosion"),
    FLY_IN_OUT("Fly In & Out"),
    ROTATE("Rotate"),
    DISTORTION("Distortion"),
    BOUNCE("Bounce");

    fun next(): BigLyricAnimation = entries[(ordinal + 1) % entries.size]
}

enum class BigLyricColorOption(val label: String, val argbHex: Long?) {
    AUTO("Auto", null),
    WHITE("White", 0xFFFFFFFF),
    CYAN("Cyan", 0xFF00E5FF),
    GOLD("Gold", 0xFFFFD54F),
    ROSE("Rose", 0xFFFF5282),
    EMERALD("Emerald", 0xFF00E676);

    fun next(): BigLyricColorOption = entries[(ordinal + 1) % entries.size]
}

val ALLOWED_FPS_OPTIONS = listOf(15, 25, 30, 60)

@Immutable
data class VisualizerConfig(
    val styleIndex: Int = 0,
    val colorScheme: VisualizerColorScheme = VisualizerColorScheme.ALBUM_ART,
    val backgroundHex: Long = 0xFF070911,
    val useOledBlackBg: Boolean = false,
    val showAlbumArtBg: Boolean = true,
    val intensity: Float = 1.0f,
    val sensitivity: Float = 1.1f,
    val frequencyTilt: Float = 0.0f,
    val animationSpeed: Float = 1.0f,
    val targetFps: Int = 60,
    val glowBlur: Float = 0.72f,
    val brightness: Float = 1.0f,
    val transparency: Float = 0.9f,
    val showTrackOverlay: Boolean = true,
    val showLyricsOverlay: Boolean = true,
    val showClockOverlay: Boolean = true,
    val lyricFontSize: LyricFontSize = LyricFontSize.NORMAL,
    val lyricTransitionEffect: LyricTransitionEffect = LyricTransitionEffect.FLOW,
    val showBigVisualizerLyrics: Boolean = false,
    val bigLyricAnimation: BigLyricAnimation = BigLyricAnimation.FADE,
    val bigLyricColor: BigLyricColorOption = BigLyricColorOption.AUTO,
    val bigLyricTransparencyPercent: Int = 20,
    val themeStyle: AppThemeStyle = AppThemeStyle.DARK_STUDIO,
    val customAccentHex: Long = 0xFF00E5FF,
    val carScreenPreset: CarScreenPreset = CarScreenPreset.DEVICE_NATIVE,
    val screensaverBrightness: Float = 0.65f,
    val favoriteStyleIndices: Set<Int> = emptySet(),
    val favoritesOnlyMode: Boolean = false,
    val castLatencyMs: Int = 0
) {
    val activeStyle: VisualizerStyle
        get() = VisualizerStyle.entries.getOrElse(styleIndex) { VisualizerStyle.CLASSIC_BARS }

    fun displayableStyles(): List<VisualizerStyle> {
        val favs = favoriteStyleIndices.filter { it in 0 until VisualizerStyle.entries.size }
        return if (favoritesOnlyMode && favs.isNotEmpty()) {
            VisualizerStyle.entries.filter { it.index in favs }
        } else {
            VisualizerStyle.entries
        }
    }
}
