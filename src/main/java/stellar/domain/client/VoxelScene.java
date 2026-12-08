package stellar.domain.client;

import com.mojang.blaze3d.vertex.*;
import it.unimi.dsi.fastutil.longs.*;
import java.io.InputStream;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/**
 * Virtual Minecraft block volume that propagates real voxel blocklight/skylight and bakes
 * authentic Minecraft block models (using {@link BlockRenderDispatcher} and the live block atlas)
 * into a static GPU {@link VertexBuffer}. Also supports loading standard Structure Block {@code .nbt} files.
 */
final class VoxelScene implements BlockAndTintGetter {
    private static final int[] DX = {1, -1, 0, 0, 0, 0};
    private static final int[] DY = {0, 0, 1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 0, 0, 1, -1};

    private final Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>(4096);
    private final Long2ByteOpenHashMap blockLights = new Long2ByteOpenHashMap(8192);
    private final Long2ByteOpenHashMap skyLights = new Long2ByteOpenHashMap(8192);

    private int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
    private int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
    private int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;

    VoxelScene() {
        blockLights.defaultReturnValue((byte) 0);
        skyLights.defaultReturnValue((byte) 14);
    }

    void set(int x, int y, int z, BlockState state) {
        long key = BlockPos.asLong(x, y, z);
        if (state == null || state.isAir()) {
            blocks.remove(key);
            return;
        }
        blocks.put(key, state);
        if (x < minX) minX = x; if (x > maxX) maxX = x;
        if (y < minY) minY = y; if (y > maxY) maxY = y;
        if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
    }

    void setIfAir(int x, int y, int z, BlockState state) {
        if (!blocks.containsKey(BlockPos.asLong(x, y, z))) set(x, y, z, state);
    }

    BlockState get(int x, int y, int z) {
        BlockState s = blocks.get(BlockPos.asLong(x, y, z));
        return s != null ? s : Blocks.AIR.defaultBlockState();
    }

    boolean isEmpty() { return blocks.isEmpty(); }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        int lx = Math.min(x0, x1), hx = Math.max(x0, x1);
        int ly = Math.min(y0, y1), hy = Math.max(y0, y1);
        int lz = Math.min(z0, z1), hz = Math.max(z0, z1);
        for (int y = ly; y <= hy; y++)
            for (int z = lz; z <= hz; z++)
                for (int x = lx; x <= hx; x++)
                    set(x, y, z, state);
    }

    /**
     * Loads a vanilla Structure Block {@code .nbt} resource into this virtual scene, anchored at {@code (ox, oy, oz)}.
     * Returns {@code true} if the resource existed and loaded cleanly.
     */
    boolean tryLoadStructure(ResourceLocation resourcePath, int ox, int oy, int oz) {
        var resOpt = Minecraft.getInstance().getResourceManager().getResource(resourcePath);
        if (resOpt.isEmpty()) return false;
        try (InputStream in = resOpt.get().open()) {
            CompoundTag root = NbtIo.readCompressed(in);
            ListTag paletteTag = root.getList("palette", Tag.TAG_COMPOUND);
            BlockState[] palette = new BlockState[paletteTag.size()];
            var lookup = BuiltInRegistries.BLOCK.asLookup();
            for (int i = 0; i < paletteTag.size(); i++) {
                palette[i] = NbtUtils.readBlockState(lookup, paletteTag.getCompound(i));
            }
            ListTag blockList = root.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < blockList.size(); i++) {
                CompoundTag entry = blockList.getCompound(i);
                int idx = entry.getInt("state");
                if (idx < 0 || idx >= palette.length) continue;
                BlockState state = palette[idx];
                if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) continue;
                ListTag p = entry.getList("pos", Tag.TAG_INT);
                set(ox + p.getInt(0), oy + p.getInt(1), oz + p.getInt(2), state);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void computeLighting() {
        blockLights.clear();
        skyLights.clear();
        if (blocks.isEmpty()) return;

        // 1. Propagate warm voxel blocklight (BFS) from lanterns, froglights, shroomlights, etc.
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue(2048);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (var it = blocks.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var e = it.next();
            int emit = e.getValue().getLightEmission();
            if (emit > 0) {
                long k = e.getLongKey();
                if (emit > (blockLights.get(k) & 0xFF)) {
                    blockLights.put(k, (byte) emit);
                    queue.enqueue(k);
                }
            }
        }
        int bMinX = minX - 15, bMaxX = maxX + 15;
        int bMinY = minY - 15, bMaxY = maxY + 15;
        int bMinZ = minZ - 15, bMaxZ = maxZ + 15;
        while (!queue.isEmpty()) {
            long cur = queue.dequeueLong();
            int lvl = blockLights.get(cur) & 0xFF;
            if (lvl <= 1) continue;
            int cx = BlockPos.getX(cur), cy = BlockPos.getY(cur), cz = BlockPos.getZ(cur);
            for (int d = 0; d < 6; d++) {
                int nx = cx + DX[d], ny = cy + DY[d], nz = cz + DZ[d];
                if (nx < bMinX || nx > bMaxX || ny < bMinY || ny > bMaxY || nz < bMinZ || nz > bMaxZ) continue;
                long nk = BlockPos.asLong(nx, ny, nz);
                BlockState ns = blocks.get(nk);
                // Allow warm glow to filter softly through cherry leaves, fences, trapdoors, lanterns, chains, and air!
                boolean passes = (ns == null)
                        || (ns.getBlock() instanceof LeavesBlock)
                        || !ns.isSolidRender(this, mpos.set(nx, ny, nz));
                int nextLvl = lvl - 1;
                if (passes && nextLvl > (blockLights.get(nk) & 0xFF)) {
                    blockLights.put(nk, (byte) nextLvl);
                    queue.enqueue(nk);
                }
            }
        }

        // 2. Column skylight attenuation for crisp roof overhangs and leafy canopy depth.
        for (int z = minZ - 1; z <= maxZ + 1; z++) {
            for (int x = minX - 1; x <= maxX + 1; x++) {
                int sky = 14;
                for (int y = maxY + 1; y >= minY - 1; y--) {
                    long k = BlockPos.asLong(x, y, z);
                    BlockState s = blocks.get(k);
                    skyLights.put(k, (byte) sky);
                    if (s != null) {
                        if (s.getBlock() instanceof LeavesBlock) {
                            sky = Math.max(7, sky - 1);
                        } else if (s.isSolidRender(this, mpos.set(x, y, z))) {
                            sky = Math.max(4, sky - 5);
                        }
                    }
                }
            }
        }
    }

    /** Automatically connects placed fences, walls, and iron bars to adjacent neighbors. */
    private void autoConnect() {
        List<long[]> updates = new ArrayList<>();
        List<BlockState> updatedStates = new ArrayList<>();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (var it = blocks.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var e = it.next();
            BlockState s = e.getValue();
            if (!(s.getBlock() instanceof FenceBlock || s.getBlock() instanceof WallBlock || s.getBlock() instanceof IronBarsBlock)) {
                continue;
            }
            long k = e.getLongKey();
            int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
            boolean n = connects(s, get(x, y, z - 1), mpos.set(x, y, z - 1), Direction.SOUTH);
            boolean so = connects(s, get(x, y, z + 1), mpos.set(x, y, z + 1), Direction.NORTH);
            boolean w = connects(s, get(x - 1, y, z), mpos.set(x - 1, y, z), Direction.EAST);
            boolean ea = connects(s, get(x + 1, y, z), mpos.set(x + 1, y, z), Direction.WEST);
            BlockState ns = s;
            if (s.getBlock() instanceof FenceBlock || s.getBlock() instanceof IronBarsBlock) {
                ns = s.setValue(CrossCollisionBlock.NORTH, n)
                      .setValue(CrossCollisionBlock.SOUTH, so)
                      .setValue(CrossCollisionBlock.WEST, w)
                      .setValue(CrossCollisionBlock.EAST, ea);
            } else if (s.getBlock() instanceof WallBlock) {
                boolean straightNS = n && so && !w && !ea;
                boolean straightEW = w && ea && !n && !so;
                boolean hasAbove = !get(x, y + 1, z).isAir();
                ns = s.setValue(WallBlock.NORTH_WALL, n ? WallSide.LOW : WallSide.NONE)
                      .setValue(WallBlock.SOUTH_WALL, so ? WallSide.LOW : WallSide.NONE)
                      .setValue(WallBlock.WEST_WALL, w ? WallSide.LOW : WallSide.NONE)
                      .setValue(WallBlock.EAST_WALL, ea ? WallSide.LOW : WallSide.NONE)
                      .setValue(WallBlock.UP, hasAbove || !(straightNS || straightEW));
            }
            if (ns != s) {
                updates.add(new long[]{k});
                updatedStates.add(ns);
            }
        }
        for (int i = 0; i < updates.size(); i++) {
            blocks.put(updates.get(i)[0], updatedStates.get(i));
        }
    }

    private boolean connects(BlockState self, BlockState neighbor, BlockPos nPos, Direction face) {
        if (neighbor.isAir()) return false;
        if (self.getBlock() instanceof FenceBlock && neighbor.getBlock() instanceof FenceBlock) return true;
        if (self.getBlock() instanceof WallBlock && neighbor.getBlock() instanceof WallBlock) return true;
        if (self.getBlock() instanceof IronBarsBlock && neighbor.getBlock() instanceof IronBarsBlock) return true;
        return neighbor.isFaceSturdy(this, nPos, face) && !(neighbor.getBlock() instanceof LeavesBlock);
    }

    /** Bakes all blocks in this virtual scene into a single static GPU VertexBuffer using real MC block models. */
    VertexBuffer bake() {
        return bake(-0.5, 0.0, 0.0);
    }

    VertexBuffer bake(double offsetX, double offsetY, double offsetZ) {
        autoConnect();
        computeLighting();
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        BufferBuilder builder = new BufferBuilder(262144);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        PoseStack pose = new PoseStack();
        RandomSource rand = RandomSource.create(20261208L);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (var it = blocks.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            var entry = it.next();
            BlockState state = entry.getValue();
            if (state.isAir()) continue;
            long key = entry.getLongKey();
            pos.set(BlockPos.getX(key), BlockPos.getY(key), BlockPos.getZ(key));
            pose.pushPose();
            pose.translate(pos.getX() + offsetX, pos.getY() + offsetY, pos.getZ() + offsetZ);
            BakedModel model = dispatcher.getBlockModel(state);
            var renderTypes = model.getRenderTypes(state, rand, ModelData.EMPTY);
            if (renderTypes.isEmpty()) {
                dispatcher.renderBatched(state, pos, this, pose, builder, true, rand, ModelData.EMPTY, null);
            } else {
                for (RenderType rt : renderTypes) {
                    dispatcher.renderBatched(state, pos, this, pose, builder, true, rand, ModelData.EMPTY, rt);
                }
            }
            pose.popPose();
        }

        VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vbo.bind();
        vbo.upload(builder.end());
        VertexBuffer.unbind();
        return vbo;
    }

    @Override
    public float getShade(Direction dir, boolean shade) {
        if (!shade) return 1.0f;
        return switch (dir) {
            case DOWN -> 0.55f;
            case UP -> 1.0f;
            case NORTH, SOUTH -> 0.82f;
            case WEST, EAST -> 0.68f;
        };
    }

    @Override
    public LevelLightEngine getLightEngine() {
        var lvl = Minecraft.getInstance().level;
        return lvl != null ? lvl.getLightEngine() : null;
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        long k = pos.asLong();
        if (layer == LightLayer.BLOCK) {
            int bl = blockLights.get(k) & 0xFF;
            BlockState s = blocks.get(k);
            if (s != null) bl = Math.max(bl, s.getLightEmission());
            return bl;
        }
        return skyLights.get(k) & 0xFF;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int amount) {
        int sky = Math.max(0, getBrightness(LightLayer.SKY, pos) - amount);
        return Math.max(sky, getBrightness(LightLayer.BLOCK, pos));
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        if (resolver == BiomeColors.WATER_COLOR_RESOLVER) return 0x3b8ea5;
        if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER) return 0x62b45c;
        return 0x6ec264;
    }

    @Override
    @Nullable
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return get(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Override
    public int getHeight() {
        return 256;
    }

    @Override
    public int getMinBuildHeight() {
        return -32;
    }
}
