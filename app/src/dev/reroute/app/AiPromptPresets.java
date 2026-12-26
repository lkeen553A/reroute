package dev.reroute.app;

import java.util.Locale;

/**
 * Curated offline AI Studio presets and English photographic CLIP prompt builder
 * for Realistic Vision 5.1 CLIP Text Encoder.
 */
public final class AiPromptPresets {

    public static final int STUDIO_ERASER = 0;
    public static final int STUDIO_SCENE = 1;
    public static final int STUDIO_REPLACE = 2;
    public static final int STUDIO_STYLE = 3;

    public static final String NEGATIVE_DEFAULT =
            "blurry, deformed, distorted face, bad anatomy, extra limbs, duplicate, ugly, "
                    + "watermark, text, logo, oversaturated, low quality, plastic skin, artifacts";

    public static final String NEGATIVE_ANIME =
            "blurry, deformed, bad anatomy, extra limbs, watermark, text, low quality, messy lines";

    public static final class Preset {
        public final String chipLabel;
        public final String ruHint;
        public final String enPrompt;
        public final String enNegative;
        public final float defaultStrength;

        Preset(String chipLabel, String hint, String enPrompt, String enNegative, float defaultStrength) {
            this.chipLabel = chipLabel;
            this.ruHint = hint;
            this.enPrompt = enPrompt;
            this.enNegative = enNegative;
            this.defaultStrength = defaultStrength;
        }
    }

    public static final Preset[] SCENE_PRESETS = new Preset[]{
            new Preset(
                    "Space",
                    "In outer space among stars, nebulae, and planet Earth",
                    "vibrant colorful outer space galaxy background, luminous cyan blue and magenta violet cosmic nebula clouds, thousands of bright twinkling stars, glowing blue planet Earth horizon curvature below, dramatic sci-fi ambient lighting, sharp 8k raw photography",
                    NEGATIVE_DEFAULT + ", solid black, empty void, pitch dark", 1.0f
            ),
            new Preset(
                    "Cyberpunk",
                    "Night cyberpunk Tokyo with neon and reflections",
                    "futuristic cyberpunk Tokyo street at night background, glowing cyan and magenta neon signs, rain wet reflections, cinematic shallow depth of field bokeh, 8k photorealistic photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Sunset beach",
                    "Tropical beach at golden sunset with ocean",
                    "tropical paradise ocean beach at golden hour sunset, warm sunlight glow, gentle turquoise waves, palm trees silhouette, dreamy clouds, natural DSLR travel photography",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Alps",
                    "Snow-capped Swiss Alps and crisp winter sky",
                    "majestic snow-capped Swiss Alps mountain peaks background, crisp bright winter sunlight, dramatic alpine sky, natural cold daylight, epic 8k landscape photography",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Autumn",
                    "Golden autumn park with falling leaves",
                    "golden autumn park alley background, vibrant orange and gold maple leaves falling, warm golden hour sunlight, creamy telephoto bokeh, photorealistic photography",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Studio",
                    "Luxury dark editorial portrait studio with rim lighting",
                    "luxury dark editorial portrait photography studio backdrop, soft dramatic rim lighting, subtle charcoal obsidian gradient background, Leica 85mm f1.4 sharp photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Dubai",
                    "Evening Dubai, skyscrapers and marina lights",
                    "Dubai marina luxury skyline at twilight dusk, glowing modern glass skyscrapers, yacht harbor water reflections, warm evening city lights, ultra sharp photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Aurora",
                    "Northern lights in a starry arctic sky",
                    "vivid emerald green and purple aurora borealis northern lights in starry arctic night sky, snowy fjords, magical cold atmospheric glow, 8k night photography",
                    NEGATIVE_DEFAULT, 1.0f
            )
    };

    public static final Preset[] REPLACE_PRESETS = new Preset[]{
            new Preset(
                    "Spacesuit",
                    "Realistic astronaut spacesuit",
                    "detailed photorealistic white NASA astronaut spacesuit with patches, metallic collar rings, natural folds and reflections, matching scene lighting, sharp raw photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Suit",
                    "Sharp business suit with a white shirt",
                    "tailored luxury dark charcoal bespoke business suit with crisp white dress shirt and silk tie, natural wool fabric folds, realistic lighting, sharp photography",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Leather jacket",
                    "Black leather biker jacket",
                    "stylish black genuine leather biker jacket with metallic zippers, realistic leather grain and natural creases, matching ambient lighting, raw photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Sunglasses",
                    "Stylish aviator sunglasses",
                    "sleek dark aviator sunglasses with subtle realistic reflections on glass lenses, natural shadows on skin, ultra sharp photorealistic detail",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Crown",
                    "Golden royal crown",
                    "ornate royal golden crown with realistic metallic specular highlights and natural shadows, sharp photorealistic detail",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Sunset sky",
                    "Vivid sunset sky with golden clouds",
                    "dramatic vivid golden orange and magenta sunset sky with glowing clouds, natural atmospheric horizon light, raw landscape photo",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Supercar",
                    "Glossy black supercar",
                    "sleek glossy black modern exotic supercar parked naturally with realistic reflections and ground contact shadows, raw automotive photography",
                    NEGATIVE_DEFAULT, 1.0f
            ),
            new Preset(
                    "Bouquet",
                    "Lush fresh rose bouquet",
                    "lush fresh bouquet of vibrant red and cream roses with green leaves, realistic petals and soft natural lighting, sharp photography",
                    NEGATIVE_DEFAULT, 1.0f
            )
    };

    public static final Preset[] STYLE_PRESETS = new Preset[]{
            new Preset(
                    "Me in space",
                    "Astronaut in a spacesuit in outer space",
                    "photorealistic astronaut wearing detailed white NASA spacesuit floating in deep indigo outer space, glowing blue planet Earth and vivid blue violet cosmic nebula with bright stars behind, dramatic cool cyan rim light, cinematic sci-fi movie still, 8k raw photo",
                    NEGATIVE_DEFAULT + ", green tint, green fog, trees, park, forest, foliage", 0.72f
            ),
            new Preset(
                    "Cyber Hero",
                    "Cyberpunk look in neon Tokyo at night",
                    "photorealistic cyberpunk hero wearing futuristic high-tech neon tactical jacket on rainy neon Tokyo night street, cyan and magenta lighting reflections, cinematic movie still, 8k raw photo",
                    NEGATIVE_DEFAULT, 0.62f
            ),
            new Preset(
                    "Knight",
                    "Medieval knight in steel armor by a castle",
                    "cinematic medieval knight wearing ornate engraved steel plate armor standing before misty stone castle, dramatic moody sunlight, epic film still, ultra detailed raw photo",
                    NEGATIVE_DEFAULT, 0.64f
            ),
            new Preset(
                    "Winter",
                    "Winter fairytale: warm coat, snow, pine trees",
                    "winter wonderland portrait wearing cozy warm wool winter coat, gentle falling snowflakes, snowy pine forest backdrop, crisp bright winter daylight, natural skin tones, 8k DSLR",
                    NEGATIVE_DEFAULT, 0.56f
            ),
            new Preset(
                    "35mm Film",
                    "Dramatic 35mm cinema film frame",
                    "cinematic 35mm movie still, dramatic golden hour chiaroscuro lighting, rich film color grading, anamorphic bokeh, Leica editorial portrait photography, ultra sharp",
                    NEGATIVE_DEFAULT, 0.48f
            ),
            new Preset(
                    "Anime",
                    "Vibrant Japanese anime film style",
                    "masterpiece modern Japanese anime film illustration, luminous sky lighting, vibrant expressive shading, crisp clean lineart, detailed scenic background",
                    NEGATIVE_ANIME, 0.68f
            ),
            new Preset(
                    "F1 Driver",
                    "Formula 1 driver on a race track",
                    "Formula 1 racing driver wearing authentic modern motorsport racing suit standing on sunny Grand Prix pit lane, race car bokeh background, crisp sports photography",
                    NEGATIVE_DEFAULT, 0.62f
            ),
            new Preset(
                    "On a yacht",
                    "Vacation on a white yacht in turquoise sea",
                    "luxury Mediterranean summer vacation portrait wearing stylish white linen resort outfit on yacht deck, sparkling turquoise ocean, warm golden sunlight, travel photography",
                    NEGATIVE_DEFAULT, 0.58f
            )
    };

    private AiPromptPresets() {
    }

    public static Preset[] getPresetsForMode(int studioMode) {
        if (studioMode == STUDIO_SCENE) return SCENE_PRESETS;
        if (studioMode == STUDIO_REPLACE) return REPLACE_PRESETS;
        if (studioMode == STUDIO_STYLE) return STYLE_PRESETS;
        return SCENE_PRESETS;
    }

    /**
     * Converts any user prompt into an optimal English CLIP prompt.
     */
    public static String buildClipPrompt(String userText, int studioMode, Preset selectedPreset) {
        String raw = userText == null ? "" : userText.trim();
        if (raw.isEmpty()) {
            if (selectedPreset != null) {
                return selectedPreset.enPrompt;
            }
            return SCENE_PRESETS[0].enPrompt;
        }
        if (selectedPreset != null && raw.equalsIgnoreCase(selectedPreset.ruHint)) {
            return selectedPreset.enPrompt;
        }

        String coreEn = raw;
        if (coreEn.length() < 4 && selectedPreset != null) {
            coreEn = selectedPreset.enPrompt;
        }

        String lower = coreEn.toLowerCase(Locale.US);
        boolean isAnime = lower.contains("anime") || lower.contains("cartoon") || lower.contains("comic")
                || lower.contains("watercolor") || lower.contains("painting");

        StringBuilder sb = new StringBuilder();
        if (studioMode == STUDIO_SCENE) {
            sb.append(coreEn);
            if (!lower.contains("background") && !lower.contains("scene")) {
                sb.append(" background scenery");
            }
            sb.append(isAnime
                    ? ", vibrant anime background art, cinematic lighting, highly detailed"
                    : ", photorealistic natural lighting, seamless depth of field, sharp 8k raw photo");
        } else if (studioMode == STUDIO_REPLACE) {
            sb.append(coreEn);
            sb.append(isAnime
                    ? ", detailed illustration, matching lighting"
                    : ", photorealistic texture, matching ambient lighting and shadows, sharp 8k raw photo");
        } else {
            sb.append(coreEn);
            sb.append(isAnime
                    ? ", masterpiece anime movie still, luminous lighting, ultra detailed"
                    : ", cinematic photorealistic portrait, natural lighting, sharp focus, 8k raw photography");
        }
        return sb.toString();
    }

    public static String buildNegativePrompt(String enPrompt, Preset selectedPreset) {
        if (selectedPreset != null && selectedPreset.enNegative != null) {
            return selectedPreset.enNegative;
        }
        String low = enPrompt == null ? "" : enPrompt.toLowerCase(Locale.US);
        if (low.contains("anime") || low.contains("cartoon") || low.contains("comic")) {
            return NEGATIVE_ANIME;
        }
        return NEGATIVE_DEFAULT;
    }
}
