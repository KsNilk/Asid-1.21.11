package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;

final class PvpSidebarFont {
    private static final Font REGULAR_FALLBACK = new Font("assets/asia/font/sf_ui_display.ttf");
    private static final Font BOLD_FALLBACK = new Font("assets/asia/font/lato_bold.ttf");
    private static final Font CJK_FALLBACK = new Font("assets/asia/font/wqy_microhei.ttf");
    private static final float SEGOE_LINE_HEIGHT = 2724F / 2048F;
    private static final float YAHEI_UI_LINE_HEIGHT = 2601F / 2048F;
    private static final float MICROHEI_LINE_HEIGHT = 2401F / 2048F;
    private static Faces faces;
    private static float pixelScale = 1;
    private static boolean chinese;

    private PvpSidebarFont() {
    }

    static void setPixelScale(float scale) {
        pixelScale = scale;
        chinese = ClientGui.isChinese();
    }

    static float width(String text, float size) {
        return width(text, size, false);
    }

    static float width(String text, float size, boolean bold) {
        if (text.isEmpty()) return 0;
        long context = NVG.INSTANCE.getVg();
        Face face = face(context, bold);
        NanoVG.nvgSave(context);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            prepare(context, face, size, NanoVG.NVG_ALIGN_LEFT);
            return NanoVG.nvgTextBounds(context, 0, 0, unformatted(text), stack.mallocFloat(4));
        } finally {
            NanoVG.nvgRestore(context);
        }
    }

    static void drawRow(String text, float x, float y, float height, Color color, float size, NvgText.Align align,
                        boolean bold, boolean halo) {
        draw(text, x, y + height * .5F, color, size, align, bold, halo);
    }

    static void drawCentered(String text, float x, float y, Color color, float size, boolean bold, boolean halo) {
        draw(text, x, y, color, size, NvgText.Align.CENTER, bold, halo);
    }

    private static void draw(String text, float x, float y, Color color, float size, NvgText.Align align,
                             boolean bold, boolean halo) {
        if (text.isEmpty() || color.getAlpha() == 0) return;
        long context = NVG.INSTANCE.getVg();
        Face face = face(context, bold);
        int horizontal = switch (align) {
            case LEFT -> NanoVG.NVG_ALIGN_LEFT;
            case CENTER -> NanoVG.NVG_ALIGN_CENTER;
            case RIGHT -> NanoVG.NVG_ALIGN_RIGHT;
        };
        String displayed = unformatted(text);
        NanoVG.nvgSave(context);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            prepare(context, face, size, horizontal);
            NVGColor fill = NVGColor.malloc(stack);
            float alpha = color.getAlpha() / 255F;
            float light = .2126F * color.getRed() + .7152F * color.getGreen() + .0722F * color.getBlue();
            if (halo && light > 255 * .45F) {
                NanoVG.nvgFillColor(context, NanoVG.nvgRGBAf(0, 0, 0, .25F * alpha, fill));
                NanoVG.nvgText(context, x, y + 1F / pixelScale, displayed);
            }
            NanoVG.nvgFillColor(context, NanoVG.nvgRGBA((byte) color.getRed(), (byte) color.getGreen(),
                (byte) color.getBlue(), (byte) color.getAlpha(), fill));
            NanoVG.nvgText(context, x, y, displayed);
        } finally {
            NanoVG.nvgRestore(context);
        }
    }

    private static void prepare(long context, Face face, float size, int horizontal) {
        // Fontstash sizes the ascent-to-descent box, while the reference sizes the em square.
        float em = Math.max(size, 6F / pixelScale);
        NanoVG.nvgFontSize(context, em * face.lineHeight());
        NanoVG.nvgFontFaceId(context, face.id());
        NanoVG.nvgFontBlur(context, 0);
        NanoVG.nvgTextLetterSpacing(context, 0);
        NanoVG.nvgTextAlign(context, horizontal | NanoVG.NVG_ALIGN_MIDDLE);
    }

    private static String unformatted(String text) {
        return text.indexOf('§') < 0 ? text : NvgText.INSTANCE.stripFormatting(text);
    }

    private static Face face(long context, boolean bold) {
        if (faces == null || faces.context() != context) {
            String windows = System.getenv("WINDIR");
            Path systemFonts = windows == null ? null : Path.of(windows, "Fonts");
            int regular = systemFont(context, systemFonts, "asid_sidebar_segoe", "segoeui.ttf", 0);
            int semibold = systemFont(context, systemFonts, "asid_sidebar_segoe_semibold", "seguisb.ttf", 0);
            int yahei = systemFont(context, systemFonts, "asid_sidebar_yahei", "msyh.ttc", 1);
            int yaheiBold = systemFont(context, systemFonts, "asid_sidebar_yahei_bold", "msyhbd.ttc", 1);
            Face regularFace = regular >= 0 ? new Face(regular, SEGOE_LINE_HEIGHT)
                : new Face(bundledFont(context, "asid_sidebar_regular", REGULAR_FALLBACK), 2444F / 2048F);
            Face boldFace = semibold >= 0 ? new Face(semibold, SEGOE_LINE_HEIGHT)
                : new Face(bundledFont(context, "asid_sidebar_bold", BOLD_FALLBACK), 1.2F);
            Face chineseFace = yahei >= 0 ? new Face(yahei, YAHEI_UI_LINE_HEIGHT)
                : new Face(bundledFont(context, "asid_sidebar_cjk", CJK_FALLBACK), MICROHEI_LINE_HEIGHT);
            Face chineseBold = yaheiBold >= 0 ? new Face(yaheiBold, YAHEI_UI_LINE_HEIGHT) : chineseFace;
            if (chineseFace.id() >= 0 && regularFace.id() >= 0) NanoVG.nvgAddFallbackFontId(context, regularFace.id(), chineseFace.id());
            if (chineseBold.id() >= 0 && boldFace.id() >= 0) NanoVG.nvgAddFallbackFontId(context, boldFace.id(), chineseBold.id());
            faces = new Faces(context, regularFace, boldFace,
                chineseFace.id() >= 0 ? chineseFace : regularFace, chineseBold.id() >= 0 ? chineseBold : boldFace);
        }
        if (chinese) return bold ? faces.chineseBold() : faces.chineseRegular();
        return bold ? faces.bold() : faces.regular();
    }

    private static int systemFont(long context, Path folder, String alias, String fileName, int index) {
        if (folder == null) return -1;
        Path file = folder.resolve(fileName);
        return Files.isRegularFile(file) ? NanoVG.nvgCreateFontAtIndex(context, alias, file.toString(), index) : -1;
    }

    private static int bundledFont(long context, String alias, Font font) {
        return NanoVG.nvgCreateFontMem(context, alias, font.getBuffer(), false);
    }

    private record Face(int id, float lineHeight) {
    }

    private record Faces(long context, Face regular, Face bold, Face chineseRegular, Face chineseBold) {
    }
}
