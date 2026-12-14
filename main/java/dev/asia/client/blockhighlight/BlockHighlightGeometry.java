package dev.asia.client.blockhighlight;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.PistonHeadBlock;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class BlockHighlightGeometry {
    static final Direction[] DIRECTIONS = Direction.values();
    static final int ALL_FACES = (1 << DIRECTIONS.length) - 1;
    static final Point[] CUBE_VERTICES = {
        new Point(0, 0, 0), new Point(1, 0, 0), new Point(0, 1, 0), new Point(1, 1, 0),
        new Point(0, 0, 1), new Point(1, 0, 1), new Point(0, 1, 1), new Point(1, 1, 1)
    };
    static final int[][] FACE_VERTICES = {
        {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}
    };
    static final List<Edge> CUBE_EDGES = cubeEdges();

    private BlockHighlightGeometry() {
    }

    record Point(float x, float y, float z) implements Comparable<Point> {
        @Override
        public int compareTo(Point other) {
            int result = Float.compare(x, other.x);
            if (result == 0) result = Float.compare(y, other.y);
            if (result == 0) result = Float.compare(z, other.z);
            return result;
        }
    }

    record Edge(Point start, Point end, int faces) {
    }

    static int faceBit(Direction face) {
        return 1 << face.ordinal();
    }

    static Direction connectedDirection(ClientWorld world, BlockPos pos, BlockState state) {
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {
            DoubleBlockHalf half = state.get(Properties.DOUBLE_BLOCK_HALF);
            Direction direction = half.getOppositeDirection();
            BlockState other = world.getBlockState(pos.offset(direction));
            return other.isOf(state.getBlock()) && other.get(Properties.DOUBLE_BLOCK_HALF) != half ? direction : null;
        }
        if (state.getBlock() instanceof ChestBlock && state.get(Properties.CHEST_TYPE) != ChestType.SINGLE) {
            Direction direction = ChestBlock.getFacing(state);
            BlockState other = world.getBlockState(pos.offset(direction));
            return other.isOf(state.getBlock()) && other.get(Properties.CHEST_TYPE) != ChestType.SINGLE
                && ChestBlock.getFacing(other) == direction.getOpposite() ? direction : null;
        }
        if (state.getBlock() instanceof BedBlock) {
            BedPart part = state.get(Properties.BED_PART);
            Direction facing = state.get(Properties.HORIZONTAL_FACING);
            Direction direction = part == BedPart.FOOT ? facing : facing.getOpposite();
            BlockState other = world.getBlockState(pos.offset(direction));
            return other.isOf(state.getBlock()) && other.get(Properties.HORIZONTAL_FACING) == facing
                && other.get(Properties.BED_PART) != part ? direction : null;
        }
        if (state.getBlock() instanceof PistonHeadBlock) {
            Direction facing = state.get(Properties.FACING);
            BlockState other = world.getBlockState(pos.offset(facing.getOpposite()));
            return other.getBlock() instanceof PistonBlock && other.get(Properties.FACING) == facing
                ? facing.getOpposite() : null;
        }
        if (state.getBlock() instanceof PistonBlock && state.get(Properties.EXTENDED)) {
            Direction facing = state.get(Properties.FACING);
            BlockState other = world.getBlockState(pos.offset(facing));
            return other.getBlock() instanceof PistonHeadBlock && other.get(Properties.FACING) == facing ? facing : null;
        }
        return null;
    }

    static int concealedFaces(ClientWorld world, BlockPos pos, BlockPos other, Direction connected) {
        int faces = 0;
        for (Direction face : DIRECTIONS) {
            boolean concealed;
            if (other == null || face == connected.getOpposite()) concealed = solidAt(world, pos.offset(face));
            else if (face == connected) concealed = solidAt(world, other.offset(face));
            else concealed = solidAt(world, pos.offset(face)) && solidAt(world, other.offset(face));
            if (concealed) faces |= faceBit(face);
        }
        return faces;
    }

    private static boolean solidAt(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isAir() && (state.getFluidState().isEmpty() || state.contains(Properties.WATERLOGGED));
    }

    static List<Edge> collisionEdges(VoxelShape shape, Box bounds) {
        if (shape == VoxelShapes.fullCube()) return CUBE_EDGES;
        List<Edge> edges = new ArrayList<>();
        shape.forEachEdge((x0, y0, z0, x1, y1, z1) -> edges.add(new Edge(
            normalize(bounds, x0, y0, z0), normalize(bounds, x1, y1, z1), ALL_FACES)));
        return edges;
    }

    static List<Edge> modelEdges(BlockStateModel model, BlockState state, BlockPos pos, BlockStateModel otherModel,
                                 BlockState otherState, BlockPos other, Direction connected, Box bounds, Random random) {
        Set<Edge> edges = new LinkedHashSet<>();
        addModelEdges(edges, model, state, pos, 0, 0, 0, bounds, random);
        if (otherModel != null) {
            addModelEdges(edges, otherModel, otherState, other, connected.getOffsetX(), connected.getOffsetY(),
                connected.getOffsetZ(), bounds, random);
        }
        return List.copyOf(edges);
    }

    private static void addModelEdges(Set<Edge> edges, BlockStateModel model, BlockState state, BlockPos pos,
                                      int x, int y, int z, Box bounds, Random random) {
        if (model == null) return;
        Vec3d offset = state.getModelOffset(pos).add(x, y, z);
        random.setSeed(state.getRenderingSeed(pos));
        for (BlockModelPart part : model.getParts(random)) {
            addQuadEdges(edges, part.getQuads(null), offset, bounds);
            for (Direction face : DIRECTIONS) addQuadEdges(edges, part.getQuads(face), offset, bounds);
        }
    }

    private static void addQuadEdges(Set<Edge> edges, List<BakedQuad> quads, Vec3d offset, Box bounds) {
        for (BakedQuad quad : quads) {
            Point previous = modelPoint(quad.position3(), offset, bounds);
            for (int corner = 0; corner < 4; corner++) {
                Point current = modelPoint(quad.getPosition(corner), offset, bounds);
                int order = previous.compareTo(current);
                if (order < 0) edges.add(new Edge(previous, current, ALL_FACES));
                if (order > 0) edges.add(new Edge(current, previous, ALL_FACES));
                previous = current;
            }
        }
    }

    private static Point modelPoint(Vector3fc vertex, Vec3d offset, Box bounds) {
        return normalize(bounds, vertex.x() + offset.x, vertex.y() + offset.y, vertex.z() + offset.z);
    }

    private static Point normalize(Box bounds, double x, double y, double z) {
        return new Point((float) ((x - bounds.minX) / Math.max(bounds.getLengthX(), 1.0E-6)),
            (float) ((y - bounds.minY) / Math.max(bounds.getLengthY(), 1.0E-6)),
            (float) ((z - bounds.minZ) / Math.max(bounds.getLengthZ(), 1.0E-6)));
    }

    private static List<Edge> cubeEdges() {
        List<Edge> edges = new ArrayList<>(12);
        for (int index = 0; index < CUBE_VERTICES.length; index++) {
            for (int axis = 0; axis < 3; axis++) {
                int axisBit = 1 << axis;
                if ((index & axisBit) != 0) continue;
                int next = index | axisBit;
                int faces = 0;
                for (Direction face : DIRECTIONS) {
                    boolean startInFace = false;
                    boolean endInFace = false;
                    for (int vertex : FACE_VERTICES[face.ordinal()]) {
                        startInFace |= vertex == index;
                        endInFace |= vertex == next;
                    }
                    if (startInFace && endInFace) faces |= faceBit(face);
                }
                edges.add(new Edge(CUBE_VERTICES[index], CUBE_VERTICES[next], faces));
            }
        }
        return List.copyOf(edges);
    }
}
