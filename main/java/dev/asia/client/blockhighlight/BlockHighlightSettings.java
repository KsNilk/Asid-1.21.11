package dev.asia.client.blockhighlight;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;

import java.util.List;

import static dev.asia.client.module.ClientSetting.color;
import static dev.asia.client.module.ClientSetting.enumValue;
import static dev.asia.client.module.ClientSetting.group;
import static dev.asia.client.module.ClientSetting.number;

public final class BlockHighlightSettings {
    public static final String MODULE_ID = "block_highlight";

    static final ClientSetting VANILLA_OUTLINE = new ClientSetting("Vanilla Outline", "Keep Minecraft's block outline alongside the custom highlight", false);
    static final Outline[] OUTLINES = {
        new Outline(true, new Colors(0x80000000, 0x80000000, false, 1), 2.5, 1, 1),
        new Outline(true, new Colors(0xFF000000, 0xFF000000, true, 0.75), 5, 0.5, 2),
        new Outline(false, new Colors(0xFF000000, 0xFFFFFFFF, false, 1), 2.5, 1, 1)
    };
    static final Fill FILL = new Fill(
        new ClientSetting("Draw Fill", "Draw colored faces on the target", true),
        new Colors(0x2700FFFF, 0x270000FF, false, 1), depth("HIDDEN_ONLY"), expansion(), sizeMultiplier(), faces());

    static final ClientSetting EASING = new ClientSetting("Smooth Movement", "Slide the highlight between targets", true);
    static final ClientSetting EASE_SPEED = number("Movement Speed", "How quickly the highlight reaches its target", 35, 5, 100, 0.5);
    static final ClientSetting IMPROVED_EASING = new ClientSetting("Frame-Time Animation", "Calculate animation timing from individual frames", false);
    static final ClientSetting FADE_IN = new ClientSetting("Fade In", "Fade in when a target appears", true);
    static final ClientSetting FADE_IN_SPEED = animationSpeed("Fade In Speed", "How quickly the highlight appears");
    static final ClientSetting FADE_OUT = new ClientSetting("Fade Out", "Fade out when the target is lost", true);
    static final ClientSetting FADE_OUT_SPEED = animationSpeed("Fade Out Speed", "How quickly the highlight disappears");
    static final ClientSetting SCALE = new ClientSetting("Animate Scale", "Grow the highlight when a target appears", true);
    static final ClientSetting SCALE_SPEED = animationSpeed("Scale Speed", "How quickly the highlight grows");
    static final ClientSetting ANIMATE_LINE_WIDTH = new ClientSetting("Animate Line Width", "Animate the outline width when a target appears", true);
    static final ClientSetting LINE_WIDTH_SPEED = animationSpeed("Line Width Speed", "How quickly the outline reaches its full width");
    static final ClientSetting ROTATIONS = new ClientSetting("Rotation", "Animate the highlight's rotation", false);
    static final ClientSetting ROTATION_SPEED = number("Rotation Speed", "How quickly the highlight rotates", 20, 5, 50, 0.1);

    static final ClientSetting ENTITIES = new ClientSetting("Entities", "Highlight targeted entities", true);
    static final ClientSetting LIQUIDS = new ClientSetting("Fluids", "Include fluids when selecting a target", true);
    static final ClientSetting SOURCE_FLUIDS_ONLY = new ClientSetting("Source Fluids Only", "Limit fluid highlights to source blocks", true);
    static final ClientSetting REQUIRE_FLUID_ITEM = new ClientSetting("Require Fluid Item", "Only target fluids when holding an appropriate item", true);
    static final ClientSetting SHOW_WITHOUT_HUD = new ClientSetting("Show Without HUD", "Keep the highlight visible when the HUD is hidden", false);
    static final ClientSetting SHOW_WITHOUT_INTERACTION = new ClientSetting("Show Without Interaction", "Show the highlight when normal block interaction is unavailable", false);
    static final ClientSetting CONNECTED_BLOCKS = new ClientSetting("Connected Blocks", "Include other parts of connected blocks such as doors and beds", true);
    static final ClientSetting UPDATE_WHEN_UNFOCUSED = new ClientSetting("Follow Missed Targets", "Continue moving the highlight as it fades after the crosshair leaves its target", false);

    static final ClientSetting CRYSTAL_HELPER = new ClientSetting("Highlight Obstruction", "Mark obstructed end crystal placement", false);
    static final ClientSetting CRYSTAL_OUTLINE_COLOR = color("Obstructed Outline Color", "Outline color for obstructed end crystal placement", 0xFFFF0000);
    static final ClientSetting CRYSTAL_FILL_COLOR = color("Obstructed Fill Color", "Fill color for obstructed end crystal placement", 0xFFFF0000);

    private BlockHighlightSettings() {
    }

    public static ClientModule createModule() {
        ClientModule module = new ClientModule(MODULE_ID, "BlockHighlight", "Customize the outline and fill of targeted blocks",
            ModuleCategory.VISUALS, false);
        module.settings().addAll(List.of(
            VANILLA_OUTLINE,
            OUTLINES[0].group("Primary Outline...", "Main outline layer"),
            OUTLINES[1].group("Secondary Outline...", "Second outline layer"),
            OUTLINES[2].group("Tertiary Outline...", "Third outline layer"),
            group("Fill...", "Color the faces of the target", FILL.enabled(), FILL.colors().primary(), FILL.colors().secondary(),
                FILL.colors().effects(), FILL.depth(), FILL.expand(), FILL.scale(), FILL.faces()),
            group("Animation...", "Animate highlight movement and visibility", EASING, EASE_SPEED, IMPROVED_EASING,
                FADE_IN, FADE_IN_SPEED, FADE_OUT, FADE_OUT_SPEED, SCALE, SCALE_SPEED, ANIMATE_LINE_WIDTH, LINE_WIDTH_SPEED,
                ROTATIONS, ROTATION_SPEED),
            group("Targets...", "Choose what the highlight can target", ENTITIES, LIQUIDS, SOURCE_FLUIDS_ONLY, REQUIRE_FLUID_ITEM,
                SHOW_WITHOUT_HUD, SHOW_WITHOUT_INTERACTION, CONNECTED_BLOCKS, UPDATE_WHEN_UNFOCUSED),
            group("Crystal Helper...", "End crystal placement feedback", CRYSTAL_HELPER, CRYSTAL_OUTLINE_COLOR, CRYSTAL_FILL_COLOR)
        ));
        return module;
    }

    static boolean enabled() {
        AsiaClient asia = AsiaClient.get();
        return asia != null && asia.modules().isEnabled(MODULE_ID);
    }

    private static ClientSetting depth(String value) {
        return enumValue("Depth Test", "Control whether the highlight appears behind blocks", value,
            "NORMAL", "ALWAYS_PASS", "HIDDEN_ONLY");
    }

    private static ClientSetting expansion() {
        return number("Expansion", "Expand or shrink each side in blocks", 0, -2, 1, 0.0625);
    }

    private static ClientSetting sizeMultiplier() {
        return number("Size Multiplier", "Scale the highlight around its center", 1, 0, 2, 0.01);
    }

    private static ClientSetting faces() {
        return enumValue("Faces", "Choose which sides of the target to draw", "ALL", "ALL", "AIR_EXPOSED", "CONCEALED", "LOOKAT");
    }

    private static ClientSetting animationSpeed(String name, String description) {
        return number(name, description, 15, 5, 25, 0.1);
    }

    record Outline(ClientSetting enabled, Colors colors, ClientSetting width, ClientSetting depth, ClientSetting expand,
                   ClientSetting scale, ClientSetting faces, ClientSetting shape, ClientSetting centerCut,
                   ClientSetting cornerCut, ClientSetting innerWidth, ClientSetting outerWidth) {
        private Outline(boolean enabled, Colors colors, double width, double innerWidth, double outerWidth) {
            this(new ClientSetting("Draw Outline", "Draw this outline layer", enabled), colors,
                number("Width", "Outline width in pixels", width, 0.5, 15, 0.1), BlockHighlightSettings.depth("ALWAYS_PASS"),
                expansion(), sizeMultiplier(), BlockHighlightSettings.faces(),
                enumValue("Shape", "Choose the geometry used for the outline", "COLLISION_SHAPE",
                    "CLASSIC_BOX", "COLLISION_SHAPE", "MODEL_SHAPE"),
                number("Center Cut", "Fraction trimmed from the middle of each edge", 0.25, 0, 0.99, 0.01),
                number("Corner Cut", "Fraction trimmed from the corners of each edge", 0, 0, 0.99, 0.01),
                number("Inner Width", "Width multiplier around the center of each edge", innerWidth, 0, 2, 0.05),
                number("Outer Width", "Width multiplier toward the corners of each edge", outerWidth, 0, 2, 0.05));
        }

        private ClientSetting group(String name, String description) {
            return ClientSetting.group(name, description, enabled, colors.primary(), colors.secondary(), colors.effects(),
                width, depth, expand, scale, faces, shape, centerCut, cornerCut, innerWidth, outerWidth);
        }
    }

    record Fill(ClientSetting enabled, Colors colors, ClientSetting depth, ClientSetting expand, ClientSetting scale,
                ClientSetting faces) {
    }

    record Colors(ClientSetting primary, ClientSetting secondary, ClientSetting rainbowPrimary, ClientSetting rainbowSecondary,
                  ClientSetting rainbowSpeed, ClientSetting rainbowDelay, ClientSetting saturation, ClientSetting brightness) {
        private Colors(int primary, int secondary, boolean rainbow, double brightness) {
            this(color("Primary Color", "First highlight color and opacity", primary),
                color("Secondary Color", "Second highlight color and opacity", secondary),
                new ClientSetting("Primary Rainbow", "Animate the hue of the first color", rainbow),
                new ClientSetting("Secondary Rainbow", "Animate the hue of the second color", rainbow),
                number("Rainbow Speed", "Hue animation speed", 5, 1, 10, 0.1),
                number("Rainbow Delay", "Hue offset of the secondary color in milliseconds", 250, -1000, 1000, 1),
                number("Saturation", "Rainbow color saturation", 1, 0, 1, 0.01),
                number("Brightness", "Rainbow color brightness", brightness, 0, 1, 0.01));
        }

        private ClientSetting effects() {
            return group("Color Effects...", "Rainbow animation for the highlight colors", rainbowPrimary, rainbowSecondary,
                rainbowSpeed, rainbowDelay, saturation, brightness);
        }
    }
}
