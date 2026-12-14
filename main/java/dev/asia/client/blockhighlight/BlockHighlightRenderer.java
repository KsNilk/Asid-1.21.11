package dev.asia.client.blockhighlight;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.asia.client.blockhighlight.BlockHighlightGeometry.Edge;
import dev.asia.client.blockhighlight.BlockHighlightGeometry.Point;
import dev.asia.client.blockhighlight.BlockHighlightSettings.Colors;
import dev.asia.client.blockhighlight.BlockHighlightSettings.Fill;
import dev.asia.client.blockhighlight.BlockHighlightSettings.Outline;
import dev.asia.client.module.ClientSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.InvalidateRenderStateCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.item.BoatItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

import static dev.asia.client.blockhighlight.BlockHighlightGeometry.*;
import static dev.asia.client.blockhighlight.BlockHighlightSettings.*;

public final class BlockHighlightRenderer {
    private static final RenderStateDataKey<Frame> FRAME = RenderStateDataKey.create(() -> "asia_block_highlight");
    private static final int COLLISION_EDGES = 1;
    private static final int MODEL_EDGES = 2;
    private static final float MIN_VISIBLE = 1.0F / 255.0F;
    private static final float GEOMETRY_EPSILON = 0.00005F;
    private static final Random MODEL_RANDOM = Random.create();
    private static final Quaternionf ROTATION = new Quaternionf();
    private static final Quaternionf ROTATION_TARGET = new Quaternionf();
    private static final float[][] OPACITY = new float[4][DIRECTIONS.length];
    private static final RenderLayer[] LINE_LAYERS = layers(true);
    private static final RenderLayer[] FILL_LAYERS = layers(false);
    private static final MatrixStack MATRICES = new MatrixStack();

    private static BufferAllocator allocator;
    private static VertexConsumerProvider.Immediate buffers;
    private static ClientWorld lastWorld;
    private static BlockGeometry cachedGeometry;
    private static Box displayBox;
    private static List<Edge> currentCollision = CUBE_EDGES;
    private static List<Edge> currentModel = CUBE_EDGES;
    private static Direction currentFace;
    private static Direction horizontalFace = Direction.NORTH;
    private static float scaleProgress;
    private static float widthProgress;
    private static long lastFrameTime;
    private static boolean crystalBlocked;

    private BlockHighlightRenderer() {
    }

    public static void initialize() {
        WorldRenderEvents.END_EXTRACTION.register(BlockHighlightRenderer::extract);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            Frame frame = context.worldState().getData(FRAME);
            return frame == null || !frame.replaceVanilla();
        });
        WorldRenderEvents.END_MAIN.register(BlockHighlightRenderer::render);
        InvalidateRenderStateCallback.EVENT.register(() -> cachedGeometry = null);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            reset();
            if (allocator != null) allocator.close();
            allocator = null;
            buffers = null;
        });
    }

    private static void extract(WorldExtractionContext context) {
        if (!BlockHighlightSettings.enabled()) {
            if (lastWorld != null) reset();
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !context.camera().isReady()
            || (client.options.hudHidden && !SHOW_WITHOUT_HUD.enabled())
            || (!client.player.getAbilities().allowModifyWorld && !context.blockOutlines() && !SHOW_WITHOUT_INTERACTION.enabled())) {
            if (lastWorld != null) reset();
            return;
        }
        ClientWorld world = context.world();
        if (world != lastWorld) {
            reset();
            lastWorld = world;
        }
        boolean fillEnabled = FILL.enabled().enabled();
        boolean outlineEnabled = OUTLINES[0].enabled().enabled();
        if (!fillEnabled && !outlineEnabled) {
            if (displayBox != null) resetAnimation();
            return;
        }

        long now = System.nanoTime();
        double seconds = IMPROVED_EASING.enabled() && lastFrameTime != 0
            ? Math.min((now - lastFrameTime) * 1.0E-9D, 0.1D) : 1.0D / Math.max(client.getCurrentFps(), 10);
        lastFrameTime = now;
        float tickProgress = context.tickCounter().getTickProgress(false);
        Entity camera = context.camera().getFocusedEntity();
        if (camera == null) return;

        HitResult hit = target(client, world, camera, tickProgress);
        Box targetBox = null;
        int concealed = 0;
        boolean rotates = false;
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            BlockState state = world.getBlockState(pos);
            if (!state.isAir() || !state.getFluidState().isEmpty()) {
                BlockGeometry geometry = blockGeometry(client, context, camera, pos, state, outlineEnabled ? requiredGeometry() : 0);
                targetBox = geometry.bounds();
                currentCollision = geometry.collision();
                currentModel = geometry.model();
                currentFace = block.getSide();
                rotates = geometry.rotates();
                if (needsConcealedFaces(fillEnabled, outlineEnabled)) {
                    concealed = concealedFaces(world, pos, geometry.otherPos(), geometry.key().connected());
                }
                crystalBlocked = CRYSTAL_HELPER.enabled() && geometry.crystalSpace() != null
                    && (!world.isAir(pos.up()) || !world.getOtherEntities(null, geometry.crystalSpace()).isEmpty());
            }
        } else if (hit instanceof EntityHitResult entityHit && ENTITIES.enabled() && !entityHit.getEntity().isInvisible()) {
            Entity entity = entityHit.getEntity();
            targetBox = entity.getBoundingBox().offset(entity.getLerpedPos(tickProgress).subtract(entity.getEntityPos()));
            currentCollision = CUBE_EDGES;
            currentModel = CUBE_EDGES;
            currentFace = null;
            crystalBlocked = false;
        }

        boolean foundTarget = targetBox != null;
        if (!foundTarget && displayBox == null) return;
        if (foundTarget) {
            displayBox = EASING.enabled() && displayBox != null && displayBox != targetBox
                ? lerp(displayBox, targetBox, factor(seconds, EASE_SPEED)) : targetBox;
            updateRotation(rotates, seconds);
        } else if (EASING.enabled() && UPDATE_WHEN_UNFOCUSED.enabled() && hit instanceof BlockHitResult miss) {
            BlockPos pos = miss.getBlockPos();
            double movement = factor(seconds, EASE_SPEED);
            displayBox = displayBox.offset((pos.getX() + 0.5 - (displayBox.minX + displayBox.maxX) * 0.5) * movement,
                (pos.getY() + 0.5 - (displayBox.minY + displayBox.maxY) * 0.5) * movement,
                (pos.getZ() + 0.5 - (displayBox.minZ + displayBox.maxZ) * 0.5) * movement);
        }

        scaleProgress = animateScale(SCALE, SCALE_SPEED, seconds, foundTarget, scaleProgress);
        widthProgress = animateScale(ANIMATE_LINE_WIDTH, LINE_WIDTH_SPEED, seconds, foundTarget, widthProgress);
        double fadeIn = FADE_IN.enabled() ? factor(seconds, FADE_IN_SPEED) : 1;
        double fadeOut = FADE_OUT.enabled() ? factor(seconds, FADE_OUT_SPEED) : 1;
        long fillOpacity = updateOpacity(0, fillEnabled && foundTarget ? faces(FILL.faces(), concealed) : 0, fadeIn, fadeOut);
        long primaryOpacity = outlineOpacity(0, outlineEnabled, foundTarget, concealed, fadeIn, fadeOut);
        long secondaryOpacity = outlineOpacity(1, outlineEnabled, foundTarget, concealed, fadeIn, fadeOut);
        long tertiaryOpacity = outlineOpacity(2, outlineEnabled, foundTarget, concealed, fadeIn, fadeOut);
        if (scaleProgress < MIN_VISIBLE || (fillOpacity | primaryOpacity | secondaryOpacity | tertiaryOpacity) == 0) {
            if (!foundTarget) resetAnimation();
            return;
        }

        long millis = now / 1_000_000L;
        Layer fillLayer = fillEnabled ? fillLayer(FILL, fillOpacity, millis) : null;
        Layer primary = outlineLayer(0, outlineEnabled, primaryOpacity, millis);
        Layer secondary = outlineLayer(1, outlineEnabled, secondaryOpacity, millis);
        Layer tertiary = outlineLayer(2, outlineEnabled, tertiaryOpacity, millis);
        if (fillLayer == null && primary == null && secondary == null && tertiary == null) return;
        context.worldState().setData(FRAME, new Frame(displayBox, ROTATIONS.enabled() ? new Quaternionf(ROTATION) : null,
            scaleProgress, fillLayer, primary, secondary, tertiary, foundTarget && !VANILLA_OUTLINE.enabled()));
    }

    private static HitResult target(MinecraftClient client, ClientWorld world, Entity camera, float tickProgress) {
        HitResult hit = client.crosshairTarget;
        if (hit instanceof EntityHitResult || !LIQUIDS.enabled()) return hit;
        if (REQUIRE_FLUID_ITEM.enabled() && !fluidItem(client.player.getMainHandStack())
            && !fluidItem(client.player.getOffHandStack())) return hit;
        Vec3d from = camera.getCameraPosVec(tickProgress);
        Vec3d to = from.add(camera.getRotationVec(tickProgress).multiply(client.player.getBlockInteractionRange()));
        BlockHitResult fluidHit = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE,
            SOURCE_FLUIDS_ONLY.enabled() ? RaycastContext.FluidHandling.SOURCE_ONLY : RaycastContext.FluidHandling.ANY, camera));
        return fluidHit.getType() == HitResult.Type.BLOCK ? fluidHit : hit;
    }

    private static boolean fluidItem(ItemStack item) {
        return item.isOf(Items.BUCKET) || item.isOf(Items.LILY_PAD) || item.getItem() instanceof BoatItem;
    }

    private static int requiredGeometry() {
        int flags = 0;
        for (Outline outline : OUTLINES) {
            if (!outline.enabled().enabled()) continue;
            flags |= switch (outline.shape().option()) {
                case "MODEL_SHAPE" -> MODEL_EDGES | COLLISION_EDGES;
                case "COLLISION_SHAPE" -> COLLISION_EDGES;
                default -> 0;
            };
        }
        return flags;
    }

    private static BlockGeometry blockGeometry(MinecraftClient client, WorldExtractionContext context, Entity camera,
                                               BlockPos pos, BlockState state, int flags) {
        ClientWorld world = context.world();
        OutlineRenderState outline = context.worldState().outlineRenderState;
        VoxelShape shape = outline != null && outline.pos().equals(pos) ? outline.shape()
            : state.getOutlineShape(world, pos, ShapeContext.of(camera));
        if (shape.isEmpty()) shape = state.getFluidState().getShape(world, pos);
        if (shape.isEmpty()) shape = VoxelShapes.fullCube();
        Direction connected = CONNECTED_BLOCKS.enabled() ? connectedDirection(world, pos, state) : null;
        BlockPos other = connected == null ? null : pos.offset(connected);
        BlockState otherState = other == null ? null : world.getBlockState(other);
        VoxelShape otherShape = other == null ? null : otherState.getOutlineShape(world, other, ShapeContext.of(camera));
        BlockStateModel model = (flags & MODEL_EDGES) == 0 ? null : client.getBlockRenderManager().getModel(state);
        BlockStateModel otherModel = model == null || otherState == null ? null : client.getBlockRenderManager().getModel(otherState);

        if (cachedGeometry != null && cachedGeometry.key().matches(pos, state, shape, connected, otherState, otherShape,
            model, otherModel, flags)) return cachedGeometry;

        VoxelShape combined = otherShape == null || otherShape.isEmpty() ? shape : VoxelShapes.union(shape, otherShape.offset(connected.getVector()));
        Box bounds = combined.getBoundingBox();
        List<Edge> collision = (flags & COLLISION_EDGES) == 0 ? CUBE_EDGES : collisionEdges(combined, bounds);
        List<Edge> modelEdges = model == null ? collision
            : modelEdges(model, state, pos, otherModel, otherState, other, connected, bounds, MODEL_RANDOM);
        Box crystalSpace = state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK)
            ? new Box(pos.getX(), pos.getY() + 1, pos.getZ(), pos.getX() + 1, pos.getY() + 3, pos.getZ() + 1) : null;
        GeometryKey key = new GeometryKey(pos, state, shape, connected, otherState, otherShape, model, otherModel, flags);
        cachedGeometry = new BlockGeometry(key, bounds.offset(pos), other, collision, modelEdges.isEmpty() ? collision : modelEdges,
            combined == VoxelShapes.fullCube(), crystalSpace);
        return cachedGeometry;
    }

    private static boolean needsConcealedFaces(boolean fillEnabled, boolean outlineEnabled) {
        if (fillEnabled && usesConcealed(FILL.faces())) return true;
        if (outlineEnabled) {
            for (Outline outline : OUTLINES) {
                if (outline.enabled().enabled() && outline.shape().option().equals("CLASSIC_BOX") && usesConcealed(outline.faces())) return true;
            }
        }
        return false;
    }

    private static boolean usesConcealed(ClientSetting faces) {
        return faces.option().equals("AIR_EXPOSED") || faces.option().equals("CONCEALED");
    }

    private static int faces(ClientSetting setting, int concealed) {
        if (currentFace == null) return ALL_FACES;
        return switch (setting.option()) {
            case "LOOKAT" -> faceBit(currentFace);
            case "AIR_EXPOSED" -> ALL_FACES ^ concealed;
            case "CONCEALED" -> concealed;
            default -> ALL_FACES;
        };
    }

    private static long outlineOpacity(int index, boolean outlineEnabled, boolean foundTarget, int concealed,
                                       double fadeIn, double fadeOut) {
        Outline outline = OUTLINES[index];
        int mask = 0;
        if (outlineEnabled && outline.enabled().enabled() && foundTarget) {
            mask = outline.shape().option().equals("CLASSIC_BOX") ? faces(outline.faces(), concealed) : ALL_FACES;
        }
        return updateOpacity(index + 1, mask, fadeIn, fadeOut);
    }

    private static long updateOpacity(int layer, int faces, double fadeIn, double fadeOut) {
        long packed = 0;
        for (int i = 0; i < DIRECTIONS.length; i++) {
            float target = (faces & (1 << i)) != 0 ? 1 : 0;
            float alpha = (float) MathHelper.lerp(target == 1 ? fadeIn : fadeOut, OPACITY[layer][i], target);
            if (Math.abs(target - alpha) < MIN_VISIBLE) alpha = target;
            OPACITY[layer][i] = alpha;
            packed |= (long) Math.round(alpha * 255) << (i * 8);
        }
        return packed;
    }

    private static float animateScale(ClientSetting enabled, ClientSetting speed, double seconds, boolean active, float progress) {
        if (!enabled.enabled()) return 1;
        float target = active ? 1 : 0;
        if (progress == target) return target;
        float value = (float) MathHelper.lerp(factor(seconds, speed), progress, target);
        return Math.abs(target - value) < MIN_VISIBLE ? target : value;
    }

    private static void updateRotation(boolean fullCube, double seconds) {
        if (!ROTATIONS.enabled()) {
            ROTATION.identity();
            return;
        }
        if (!fullCube || currentFace == null) {
            ROTATION_TARGET.identity();
        } else if (currentFace.getAxis().isHorizontal()) {
            horizontalFace = currentFace;
            ROTATION_TARGET.set(currentFace.getRotationQuaternion());
        } else {
            float pitch = currentFace == Direction.UP ? -(float) Math.PI / 2 : (float) Math.PI / 2;
            ROTATION_TARGET.set(horizontalFace.getRotationQuaternion()).rotateX(pitch);
        }
        ROTATION.nlerp(ROTATION_TARGET, (float) factor(seconds, ROTATION_SPEED));
    }

    private static double factor(double seconds, ClientSetting speed) {
        return -Math.expm1(-seconds * speed.number());
    }

    private static Box lerp(Box current, Box target, double delta) {
        if (current == target || current.equals(target)) return target;
        if (Math.abs(current.minX - target.minX) < GEOMETRY_EPSILON && Math.abs(current.minY - target.minY) < GEOMETRY_EPSILON
            && Math.abs(current.minZ - target.minZ) < GEOMETRY_EPSILON && Math.abs(current.maxX - target.maxX) < GEOMETRY_EPSILON
            && Math.abs(current.maxY - target.maxY) < GEOMETRY_EPSILON && Math.abs(current.maxZ - target.maxZ) < GEOMETRY_EPSILON) return target;
        return new Box(MathHelper.lerp(delta, current.minX, target.minX), MathHelper.lerp(delta, current.minY, target.minY),
            MathHelper.lerp(delta, current.minZ, target.minZ), MathHelper.lerp(delta, current.maxX, target.maxX),
            MathHelper.lerp(delta, current.maxY, target.maxY), MathHelper.lerp(delta, current.maxZ, target.maxZ));
    }

    private static Layer fillLayer(Fill fill, long opacity, long millis) {
        if (opacity == 0 || fill.scale().number() <= 0) return null;
        int crystal = crystalBlocked ? CRYSTAL_FILL_COLOR.color() : 0;
        int start = color(fill.colors(), true, millis, crystal);
        int end = color(fill.colors(), false, millis, crystal);
        if (((start | end) >>> 24) == 0) return null;
        return new Layer(FILL_LAYERS[depthMode(fill.depth())], null, start, end, opacity,
            (float) fill.expand().number() + GEOMETRY_EPSILON, (float) fill.scale().number(), 0, 0, 0, 0, 0);
    }

    private static Layer outlineLayer(int index, boolean enabled, long opacity, long millis) {
        Outline outline = OUTLINES[index];
        float width = (float) outline.width().number() * widthProgress;
        if (!enabled || !outline.enabled().enabled() || opacity == 0 || width < MIN_VISIBLE || outline.scale().number() <= 0
            || (outline.innerWidth().number() == 0 && outline.outerWidth().number() == 0)) return null;
        int crystal = crystalBlocked ? CRYSTAL_OUTLINE_COLOR.color() : 0;
        int start = color(outline.colors(), true, millis, crystal);
        int end = color(outline.colors(), false, millis, crystal);
        if (((start | end) >>> 24) == 0) return null;
        List<Edge> edges = switch (outline.shape().option()) {
            case "MODEL_SHAPE" -> currentModel;
            case "COLLISION_SHAPE" -> currentCollision;
            default -> CUBE_EDGES;
        };
        float corner = (float) outline.cornerCut().number();
        float center = (float) outline.centerCut().number();
        if (corner + center >= 1) return null;
        return new Layer(LINE_LAYERS[depthMode(outline.depth())], edges, start, end, opacity,
            (float) outline.expand().number() + GEOMETRY_EPSILON, (float) outline.scale().number(), width, center, corner,
            (float) outline.innerWidth().number(), (float) outline.outerWidth().number());
    }

    private static int color(Colors colors, boolean primary, long millis, int crystal) {
        int configured = (primary ? colors.primary() : colors.secondary()).color();
        if (crystalBlocked) return ColorHelper.scaleAlpha(crystal, ColorHelper.getAlphaFloat(configured));
        if (!(primary ? colors.rainbowPrimary() : colors.rainbowSecondary()).enabled()) return configured;
        double time = millis + (primary ? 0 : colors.rainbowDelay().number());
        double cycle = time * colors.rainbowSpeed().number() / 18000.0;
        int rgb = Color.HSBtoRGB((float) (cycle - Math.floor(cycle)), (float) colors.saturation().number(), (float) colors.brightness().number());
        return ColorHelper.withAlpha(ColorHelper.getAlpha(configured), rgb);
    }

    private static void render(WorldRenderContext context) {
        Frame frame = context.worldState().getData(FRAME);
        if (frame == null) return;
        if (buffers == null) {
            allocator = new BufferAllocator(4096);
            buffers = VertexConsumerProvider.immediate(allocator);
        }
        Vec3d camera = context.worldState().cameraRenderState.pos;
        Box box = frame.box();
        MATRICES.loadIdentity();
        try {
            MATRICES.translate((box.minX + box.maxX) * 0.5 - camera.x, (box.minY + box.maxY) * 0.5 - camera.y,
                (box.minZ + box.maxZ) * 0.5 - camera.z);
            if (frame.rotation() != null) MATRICES.multiply(frame.rotation());
            MatrixStack.Entry matrix = MATRICES.peek();
            drawLayer(frame.fill(), frame, matrix);
            drawLayer(frame.tertiary(), frame, matrix);
            drawLayer(frame.secondary(), frame, matrix);
            drawLayer(frame.primary(), frame, matrix);
        } finally {
            buffers.draw();
        }
    }

    private static void drawLayer(Layer layer, Frame frame, MatrixStack.Entry matrix) {
        if (layer == null) return;
        float scale = frame.scale() * layer.scale();
        float sizeX = Math.max(0, (float) frame.box().getLengthX() + 2 * layer.expand()) * scale;
        float sizeY = Math.max(0, (float) frame.box().getLengthY() + 2 * layer.expand()) * scale;
        float sizeZ = Math.max(0, (float) frame.box().getLengthZ() + 2 * layer.expand()) * scale;
        if (sizeX == 0 && sizeY == 0 && sizeZ == 0) return;
        VertexConsumer vertices = buffers.getBuffer(layer.renderLayer());
        if (layer.edges() == null) {
            drawFaces(vertices, matrix, layer, sizeX, sizeY, sizeZ);
        } else {
            for (int i = 0; i < layer.edges().size(); i++) {
                Edge edge = layer.edges().get(i);
                int opacity = edgeOpacity(layer.opacity(), edge.faces());
                if (opacity != 0) drawEdge(vertices, matrix, layer, edge, opacity, sizeX, sizeY, sizeZ);
            }
        }
    }

    private static void drawFaces(VertexConsumer vertices, MatrixStack.Entry matrix, Layer layer,
                                  float sizeX, float sizeY, float sizeZ) {
        for (int face = 0; face < FACE_VERTICES.length; face++) {
            int opacity = (int) (layer.opacity() >>> (face * 8)) & 255;
            if (opacity == 0) continue;
            for (int index : FACE_VERTICES[face]) {
                Point p = CUBE_VERTICES[index];
                int color = cornerColor(layer, p, opacity);
                vertices.vertex(matrix, (p.x() - 0.5F) * sizeX, (p.y() - 0.5F) * sizeY, (p.z() - 0.5F) * sizeZ).color(color);
            }
        }
    }

    private static int edgeOpacity(long opacity, int faces) {
        int alpha = 0;
        while (faces != 0 && alpha < 255) {
            int face = Integer.numberOfTrailingZeros(faces);
            alpha = Math.max(alpha, (int) (opacity >>> (face * 8)) & 255);
            faces &= faces - 1;
        }
        return alpha;
    }

    private static int cornerColor(Layer layer, Point point, int opacity) {
        int color = layer.startColor();
        if (color != layer.endColor()) {
            float diagonal = (point.x() + point.y() + point.z()) / 3F;
            color = ColorHelper.lerp(MathHelper.clamp(diagonal, 0F, 1F), color, layer.endColor());
        }
        return ColorHelper.withAlpha((ColorHelper.getAlpha(color) * opacity + 127) / 255, color);
    }

    private static void drawEdge(VertexConsumer vertices, MatrixStack.Entry matrix, Layer layer, Edge edge, int opacity,
                                 float sizeX, float sizeY, float sizeZ) {
        Point a = edge.start();
        Point b = edge.end();
        float dx = (b.x() - a.x()) * sizeX;
        float dy = (b.y() - a.y()) * sizeY;
        float dz = (b.z() - a.z()) * sizeZ;
        float squaredLength = dx * dx + dy * dy + dz * dz;
        if (squaredLength <= 1.0E-12F) return;
        float inverseLength = (float) (1.0 / Math.sqrt(squaredLength));
        float nx = dx * inverseLength;
        float ny = dy * inverseLength;
        float nz = dz * inverseLength;
        float x = (a.x() - 0.5F) * sizeX;
        float y = (a.y() - 0.5F) * sizeY;
        float z = (a.z() - 0.5F) * sizeZ;
        int c1 = cornerColor(layer, a, opacity);
        int c2 = cornerColor(layer, b, opacity);
        if (layer.centerCut() == 0 && layer.cornerCut() == 0 && layer.innerWidth() == 1 && layer.outerWidth() == 1) {
            lineVertex(vertices, matrix, x, y, z, c1, nx, ny, nz, layer.width());
            lineVertex(vertices, matrix, x + dx, y + dy, z + dz, c2, nx, ny, nz, layer.width());
            return;
        }
        float outer = layer.cornerCut() * 0.5F;
        float inner = 0.5F * (1 - layer.centerCut());
        float widthOuter = layer.width() * layer.outerWidth();
        float widthInner = layer.width() * layer.innerWidth();
        if (inner <= outer) return;
        lineVertex(vertices, matrix, x + dx * outer, y + dy * outer, z + dz * outer,
            ColorHelper.lerp(outer, c1, c2), nx, ny, nz, widthOuter);
        lineVertex(vertices, matrix, x + dx * inner, y + dy * inner, z + dz * inner,
            ColorHelper.lerp(inner, c1, c2), nx, ny, nz, widthInner);
        lineVertex(vertices, matrix, x + dx * (1 - inner), y + dy * (1 - inner), z + dz * (1 - inner),
            ColorHelper.lerp(1 - inner, c1, c2), nx, ny, nz, widthInner);
        lineVertex(vertices, matrix, x + dx * (1 - outer), y + dy * (1 - outer), z + dz * (1 - outer),
            ColorHelper.lerp(1 - outer, c1, c2), nx, ny, nz, widthOuter);
    }

    private static void lineVertex(VertexConsumer vertices, MatrixStack.Entry matrix, float x, float y, float z,
                                   int color, float nx, float ny, float nz, float width) {
        vertices.vertex(matrix, x, y, z).color(color).normal(matrix, nx, ny, nz).lineWidth(width);
    }

    private static RenderLayer[] layers(boolean lines) {
        DepthTestFunction[] functions = {DepthTestFunction.LEQUAL_DEPTH_TEST, DepthTestFunction.NO_DEPTH_TEST, DepthTestFunction.GREATER_DEPTH_TEST};
        String name = lines ? "block_highlight_outline" : "block_highlight_fill";
        RenderLayer[] layers = new RenderLayer[functions.length];
        for (int i = 0; i < functions.length; i++) {
            String layerName = name + "_" + i;
            RenderPipeline.Builder builder = lines ? RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
                : RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS);
            RenderPipeline pipeline = RenderPipelines.register(builder.withLocation(Identifier.of("asia", "pipeline/" + layerName))
                .withBlend(BlendFunction.TRANSLUCENT).withCull(false).withDepthWrite(false).withDepthTestFunction(functions[i]).build());
            RenderSetup.Builder setup = RenderSetup.builder(pipeline).expectedBufferSize(4096);
            if (!lines) setup.translucent();
            layers[i] = RenderLayer.of("asia_" + layerName, setup.build());
        }
        return layers;
    }

    private static int depthMode(ClientSetting setting) {
        return switch (setting.option()) {
            case "ALWAYS_PASS" -> 1;
            case "HIDDEN_ONLY" -> 2;
            default -> 0;
        };
    }

    private static void reset() {
        lastWorld = null;
        cachedGeometry = null;
        lastFrameTime = 0;
        resetAnimation();
    }

    private static void resetAnimation() {
        displayBox = null;
        currentCollision = CUBE_EDGES;
        currentModel = CUBE_EDGES;
        currentFace = null;
        horizontalFace = Direction.NORTH;
        ROTATION.identity();
        scaleProgress = 0;
        widthProgress = 0;
        crystalBlocked = false;
        for (float[] opacity : OPACITY) Arrays.fill(opacity, 0);
    }

    private record GeometryKey(BlockPos pos, BlockState state, VoxelShape shape, Direction connected, BlockState otherState,
                               VoxelShape otherShape, BlockStateModel model, BlockStateModel otherModel, int flags) {
        boolean matches(BlockPos pos, BlockState state, VoxelShape shape, Direction connected, BlockState otherState,
                        VoxelShape otherShape, BlockStateModel model, BlockStateModel otherModel, int flags) {
            return this.flags == flags && this.state == state && this.connected == connected && this.otherState == otherState
                && this.model == model && this.otherModel == otherModel && this.pos.equals(pos)
                && this.shape == shape && this.otherShape == otherShape;
        }
    }

    private record BlockGeometry(GeometryKey key, Box bounds, BlockPos otherPos, List<Edge> collision, List<Edge> model,
                                 boolean rotates, Box crystalSpace) {
    }

    private record Layer(RenderLayer renderLayer, List<Edge> edges, int startColor, int endColor, long opacity,
                         float expand, float scale, float width, float centerCut, float cornerCut, float innerWidth,
                         float outerWidth) {
    }

    private record Frame(Box box, Quaternionf rotation, float scale, Layer fill, Layer primary, Layer secondary,
                         Layer tertiary, boolean replaceVanilla) {
    }
}
