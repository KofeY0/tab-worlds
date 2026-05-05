package locator.tab_worlds;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ModConfig {
    public static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue SHOW_ICONS;

    public static final ModConfigSpec.ConfigValue<String> OVERWORLD_COLOR_START;
    public static final ModConfigSpec.ConfigValue<String> OVERWORLD_COLOR_END;

    public static final ModConfigSpec.ConfigValue<String> NETHER_COLOR_START;
    public static final ModConfigSpec.ConfigValue<String> NETHER_COLOR_END;

    public static final ModConfigSpec.ConfigValue<String> END_COLOR_START;
    public static final ModConfigSpec.ConfigValue<String> END_COLOR_END;

    static {
        BUILDER.comment("--- TAB WORLDS SETTINGS ---").push("general");

        SHOW_ICONS = BUILDER
                .comment("Show dimension icons next to nicknames?")
                .define("show_icons", true);

        BUILDER.pop();

        BUILDER.comment("--- COLOR SETTINGS (HEX colors, example: #55FF55) ---").push("colors");

        // Цвета Обычного мира
        OVERWORLD_COLOR_START = BUILDER.comment("Gradient start color (Overworld)").define("overworld_start", "#55FF55");
        OVERWORLD_COLOR_END = BUILDER.comment("Gradient end color (Overworld)").define("overworld_end", "#55FF55");

        // Цвета Незера
        NETHER_COLOR_START = BUILDER.comment("Gradient start color (Nether)").define("nether_start", "#FF5555");
        NETHER_COLOR_END = BUILDER.comment("Gradient end color (Nether)").define("nether_end", "#FF5555");

        // Цвета Энда
        END_COLOR_START = BUILDER.comment("Gradient start color (The End)").define("end_start", "#FF55FF");
        END_COLOR_END = BUILDER.comment("Gradient end color (The End)").define("end_end", "#FF55FF");

        BUILDER.pop();
        SPEC = BUILDER.build();
    }
}