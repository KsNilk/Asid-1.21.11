package dev.asia.client.ui;

import dev.asia.client.AsiaClient;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class AsiaFonts {
    public static final Identifier UI = Identifier.of(AsiaClient.MOD_ID, "ui");
    public static final Identifier BRAND = Identifier.of(AsiaClient.MOD_ID, "brand");
    public static final Identifier COMPACT = Identifier.of(AsiaClient.MOD_ID, "compact");
    public static final Identifier TITLE = Identifier.of(AsiaClient.MOD_ID, "title");
    public static final Identifier LATO = Identifier.of(AsiaClient.MOD_ID, "lato");
    public static final Identifier BIT = Identifier.of(AsiaClient.MOD_ID, "bit_font");

    private AsiaFonts() {
    }

    public static Text ui(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(UI)));
    }

    public static Text brand(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(BRAND)));
    }

    public static Text compact(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(COMPACT)));
    }

    public static Text title(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(TITLE)));
    }

    public static Text lato(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(LATO)));
    }

    public static Text bit(String value) {
        return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(BIT)));
    }
}
