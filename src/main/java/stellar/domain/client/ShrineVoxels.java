package stellar.domain.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import stellar.Stellar;

/**
 * Authentic Minecraft voxel blueprints for the Astral Shrine domain, matching the
 * classic lakeside composition:
 * <ul>
 *   <li>Single grand foreground vermilion Entrance Torii straddling the bridge start</li>
 *   <li>Warm timber lantern bridge with submerged pilings</li>
 *   <li>Wide three-pavilion lakeside stilt shrine with glowing shoji windows &amp; sweeping deepslate-tile roofs</li>
 *   <li>Two colossal glowing weeping-cherry blossom islands (+ two closer weeping cherry islets)</li>
 * </ul>
 * Each section also checks for an optional override Structure Block {@code .nbt} file under
 * {@code assets/stellar_spells/structures/} so custom in-game builds can drop right in.
 */
final class ShrineVoxels {
    // Palette states
    private static final BlockState SPRUCE_SLAB_BOT = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState SPRUCE_SLAB_TOP = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState DARK_OAK_SLAB_BOT = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState DARK_OAK_SLAB_TOP = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState MANGROVE_SLAB_BOT = Blocks.MANGROVE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState MANGROVE_SLAB_TOP = Blocks.MANGROVE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState TILE_SLAB_BOT = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    private static final BlockState TILE_SLAB_TOP = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);

    private static final BlockState SPRUCE_PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState DARK_OAK_PLANKS = Blocks.DARK_OAK_PLANKS.defaultBlockState();
    private static final BlockState MANGROVE_PLANKS = Blocks.MANGROVE_PLANKS.defaultBlockState();
    private static final BlockState DARK_OAK_LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
    private static final BlockState SPRUCE_LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState STRIPPED_SPRUCE_X = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private static final BlockState STRIPPED_MANGROVE = Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState();
    private static final BlockState STRIPPED_MANGROVE_X = Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private static final BlockState MANGROVE_WOOD = Blocks.MANGROVE_WOOD.defaultBlockState();
    private static final BlockState STRIPPED_OAK_X = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);

    private static final BlockState SPRUCE_FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
    private static final BlockState DARK_OAK_FENCE = Blocks.DARK_OAK_FENCE.defaultBlockState();
    private static final BlockState MANGROVE_FENCE = Blocks.MANGROVE_FENCE.defaultBlockState();
    private static final BlockState OAK_FENCE = Blocks.OAK_FENCE.defaultBlockState();

    private static final BlockState DEEPSLATE_TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState DEEPSLATE_BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState POLISHED_DEEPSLATE = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState COBBLED_DEEPSLATE = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    private static final BlockState COBBLESTONE = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState MOSSY_COBBLE = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    private static final BlockState CHERRY_LOG = Blocks.CHERRY_LOG.defaultBlockState();
    private static final BlockState CHERRY_WOOD = Blocks.CHERRY_WOOD.defaultBlockState();
    private static final BlockState CHERRY_LEAVES = Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState AZALEA_LEAVES = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState FLOWERING_AZALEA = Blocks.FLOWERING_AZALEA.defaultBlockState();
    private static final BlockState LILY_PAD = Blocks.LILY_PAD.defaultBlockState();

    private static final BlockState FROGLIGHT = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState SHROOMLIGHT = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState GOLD_BLOCK = Blocks.GOLD_BLOCK.defaultBlockState();
    private static final BlockState RED_WOOL = Blocks.RED_WOOL.defaultBlockState();
    private static final BlockState QUARTZ_SLAB_TOP = Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    private static final BlockState LANTERN_SIT = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
    private static final BlockState LANTERN_HANG = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();

    private ShrineVoxels() {}

    private static BlockState tileStairs(Direction facing, Half half) {
        return Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, facing)
                .setValue(StairBlock.HALF, half);
    }

    private static BlockState spruceStairs(Direction facing, Half half) {
        return Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, facing)
                .setValue(StairBlock.HALF, half);
    }

    private static BlockState shojiTrapdoor(Direction facing) {
        return Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, facing)
                .setValue(TrapDoorBlock.OPEN, true);
    }

    private static BlockState pinkPetals(int amount, Direction facing) {
        return Blocks.PINK_PETALS.defaultBlockState()
                .setValue(PinkPetalsBlock.AMOUNT, Math.max(1, Math.min(4, amount)))
                .setValue(PinkPetalsBlock.FACING, facing);
    }

    private static double hash(int x, int y, int z) {
        double v = Math.sin(x * 127.1 + y * 311.7 + z * 74.7) * 43758.5453;
        return v - Math.floor(v);
    }

    /** Grand foreground Entrance Torii straddling the bridge entrance (z = 2). */
    static VertexBuffer bakeBridgeEntrance() {
        VoxelScene v = new VoxelScene();
        if (!v.tryLoadStructure(new ResourceLocation(Stellar.ID, "structures/domain_entrance.nbt"), -10, -4, -2)) {
            buildGrandEntranceTorii(v, 0, 2);
        }
        return v.bake(-0.5, 0.0, 0.0);
    }

    /** 8-block timber bridge segment (deck top sits at y = 0.50 matching DomainFloor's DARK_OAK_SLAB). */
    static VertexBuffer bakeBridgeSpan(boolean accent) {
        VoxelScene v = new VoxelScene();
        for (int z = 0; z < 8; z++) {
            // Walkable deck: x = -4..+4 at y = 0 (bottom slab -> top y = 0.50).
            for (int x = -3; x <= 3; x++) {
                v.set(x, 0, z, SPRUCE_SLAB_BOT);
            }
            v.set(-4, 0, z, DARK_OAK_SLAB_BOT);
            v.set( 4, 0, z, DARK_OAK_SLAB_BOT);

            // Underwater cross-beams & stringers so reflections & downward views look solidly built.
            v.set(-4, -1, z, DARK_OAK_SLAB_TOP);
            v.set( 4, -1, z, DARK_OAK_SLAB_TOP);
            if (z % 4 == 0) {
                for (int x = -5; x <= 5; x++) v.set(x, -1, z, SPRUCE_SLAB_TOP);
            }

            // Vermilion / spruce side curb & fence railings at x = ±5.
            v.set(-5, 0, z, MANGROVE_PLANKS);
            v.set( 5, 0, z, MANGROVE_PLANKS);
            if (z == 0) {
                // Sturdy newel posts & submerged piers every 8 blocks.
                for (int side : new int[]{-5, 5}) {
                    for (int y = -4; y <= 1; y++) v.set(side, y, z, DARK_OAK_LOG);
                    if (accent) {
                        v.set(side, 2, z, STRIPPED_MANGROVE);
                        v.set(side, 3, z, LANTERN_SIT);
                    } else {
                        v.set(side, 2, z, LANTERN_SIT);
                    }
                }
                if (accent) {
                    // Inner submerged trestle pilings under accent bays.
                    for (int y = -4; y <= -1; y++) {
                        v.set(-2, y, z, DARK_OAK_LOG);
                        v.set( 2, y, z, DARK_OAK_LOG);
                    }
                }
            } else {
                v.set(-5, 1, z, MANGROVE_FENCE);
                v.set( 5, 1, z, MANGROVE_FENCE);
            }
        }
        return v.bake(-0.5, 0.0, 0.0);
    }

    /** Bridge wharf joining z = 80 smoothly up to the shrine stilt veranda. */
    static VertexBuffer bakeBridgeWharf() {
        VoxelScene v = new VoxelScene();
        for (int z = 79; z <= 82; z++) {
            for (int x = -5; x <= 5; x++) {
                v.set(x, -1, z, DARK_OAK_PLANKS);
                v.set(x, 0, z, Math.abs(x) >= 4 ? DARK_OAK_SLAB_BOT : SPRUCE_SLAB_BOT);
            }
        }
        for (int side : new int[]{-6, 6}) {
            for (int y = -4; y <= 1; y++) v.set(side, y, 80, DARK_OAK_LOG);
            v.set(side, 2, 80, POLISHED_DEEPSLATE);
            v.set(side, 3, 80, LANTERN_SIT);
        }
        return v.bake(-0.5, 0.0, 0.0);
    }

    /** Grand horizontal three-pavilion lakeside stilt shrine + background cherry blossom framing. */
    static VertexBuffer bakeShrine() {
        VoxelScene v = new VoxelScene();
        if (!v.tryLoadStructure(new ResourceLocation(Stellar.ID, "structures/domain_shrine.nbt"), -38, -4, -24)) {
            buildThreePavilionShrine(v);
        }
        return v.bake(-0.5, 0.0, 0.0);
    }

    /** Midground giant glowing weeping cherry blossom islands + closer weeping cherry islets + lily pads. */
    static VertexBuffer bakeSceneProps() {
        VoxelScene v = new VoxelScene();
        if (!v.tryLoadStructure(new ResourceLocation(Stellar.ID, "structures/domain_props.nbt"), -60, -4, 0)) {
            // Hero pair: colossal weeping cherry blossom islands framing left & right of the bridge!
            buildCherryIsland(v, -38, 42, 11, 25, true, 101);
            buildCherryIsland(v,  38, 42, 11, 25, false, 202);

            // Closer intimate weeping cherry islets creating rich foreground-to-midground depth!
            buildSmallCherryIslet(v, -21, 23, 303);
            buildSmallCherryIslet(v,  21, 23, 404);

            // Gentle shoreline lily-pad clusters floating around the cherry islets & bridge edges.
            scatterLilyPads(v, -22, 24, 11, 505);
            scatterLilyPads(v,  22, 24, 11, 606);
            scatterLilyPads(v, -36, 44, 15, 707);
            scatterLilyPads(v,  36, 44, 15, 808);
        }
        return v.bake(-0.5, 0.0, 0.0);
    }

    // ==================== ENTRANCE GRAND TORII ====================

    private static void buildGrandEntranceTorii(VoxelScene v, int cx, int cz) {
        // Two massive vermilion pillars at x = ±6 rising out of dark stone bases in the water.
        for (int side : new int[]{-6, 6}) {
            int px = cx + side;
            // Stone plinth in water (y = -4..1)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = -4; y <= 0; y++) {
                        v.set(px + dx, y, cz + dz, (y == 0) ? POLISHED_DEEPSLATE : DEEPSLATE_BRICKS);
                    }
                }
            }
            v.set(px, 1, cz, POLISHED_DEEPSLATE);
            // Vermilion pillar shaft (y = 2..11)
            for (int y = 2; y <= 11; y++) {
                v.set(px, y, cz, STRIPPED_MANGROVE);
            }
            // Side bracket lanterns at entrance base
            int innerX = px + (side < 0 ? 1 : -1);
            v.set(innerX, 1, cz - 1, DARK_OAK_LOG);
            v.set(innerX, 2, cz - 1, LANTERN_SIT);
            // Hanging lanterns beneath outer nuki beam
            int hangX = px + (side < 0 ? -1 : 1);
            v.set(hangX, 8, cz, CHAIN);
            v.set(hangX, 7, cz, LANTERN_HANG);
        }

        // Lower tie beam (nuki) at y = 9, extending out to x = ±8
        for (int x = cx - 8; x <= cx + 8; x++) {
            v.set(x, 9, cz, STRIPPED_MANGROVE_X);
        }
        v.set(cx - 8, 9, cz, MANGROVE_WOOD);
        v.set(cx + 8, 9, cz, MANGROVE_WOOD);

        // Central name tablet (gakuzuka) with subtle gold trim
        v.set(cx, 10, cz, DARK_OAK_PLANKS);
        v.set(cx, 10, cz - 1, GOLD_BLOCK);
        v.set(cx, 10, cz + 1, GOLD_BLOCK);

        // Braided sacred rope (shimenawa) gently sagging across the opening at y = 7..8
        for (int x = cx - 5; x <= cx + 5; x++) {
            int sag = (Math.abs(x - cx) <= 2) ? 7 : 8;
            v.set(x, sag, cz - 1, STRIPPED_OAK_X);
            if (Math.abs(x - cx) == 0 || Math.abs(x - cx) == 2 || Math.abs(x - cx) == 4) {
                v.set(x, sag - 1, cz - 1, QUARTZ_SLAB_TOP);
            }
        }

        // Upper curved kasagi lintel (y = 11..13) with dark deepslate-tile upturned wings
        for (int x = cx - 9; x <= cx + 9; x++) {
            int dist = Math.abs(x - cx);
            int lift = dist >= 8 ? 1 : 0;
            v.set(x, 11 + lift, cz, MANGROVE_PLANKS);
            v.set(x, 12 + lift, cz, DEEPSLATE_TILES);
            v.set(x, 12 + lift, cz - 1, tileStairs(Direction.SOUTH, Half.BOTTOM));
            v.set(x, 12 + lift, cz + 1, tileStairs(Direction.NORTH, Half.BOTTOM));
            if (dist <= 7) {
                v.set(x, 13, cz, TILE_SLAB_BOT);
            }
        }
        // Sweeping upturned wing tips at x = ±10
        for (int side : new int[]{-10, 10}) {
            Direction outDir = side < 0 ? Direction.EAST : Direction.WEST;
            v.set(cx + side, 12, cz, MANGROVE_SLAB_TOP);
            v.set(cx + side, 13, cz, tileStairs(outDir, Half.BOTTOM));
            v.set(cx + side, 13, cz - 1, TILE_SLAB_BOT);
            v.set(cx + side, 13, cz + 1, TILE_SLAB_BOT);
        }
    }

    // ==================== GRAND 3-PAVILION LAKESIDE STILT SHRINE ====================

    private static void buildThreePavilionShrine(VoxelScene v) {
        // 1. Entry stair ramp bridging z = -22..-17 from bridge level (y = 0.5) up to shrine deck (y = 3).
        for (int x = -5; x <= 5; x++) {
            for (int y = -4; y <= 0; y++) {
                v.set(x, y, -22, DARK_OAK_LOG);
                v.set(x, y, -18, DARK_OAK_LOG);
            }
            v.set(x, 1, -21, spruceStairs(Direction.SOUTH, Half.BOTTOM));
            v.set(x, 1, -20, SPRUCE_PLANKS);
            v.set(x, 2, -19, spruceStairs(Direction.SOUTH, Half.BOTTOM));
            v.set(x, 2, -18, SPRUCE_PLANKS);
            v.set(x, 3, -17, spruceStairs(Direction.SOUTH, Half.BOTTOM));
        }
        for (int side : new int[]{-6, 6}) {
            for (int y = -4; y <= 3; y++) {
                v.set(side, y, -21, DARK_OAK_LOG);
                v.set(side, y, -18, DARK_OAK_LOG);
            }
            v.set(side, 2, -21, LANTERN_SIT);
            v.set(side, 4, -18, LANTERN_SIT);
        }

        // 2. Central Grand Sanctuary Deck & Water Stilts (x = -16..+16, z = -16..+10, deck y = 3)
        buildStiltDeck(v, -16, 16, -16, 10, 3);
        // Veranda railings along front flanking the stairs
        for (int x = -16; x <= 16; x++) {
            if (Math.abs(x) > 5) {
                v.set(x, 4, -16, SPRUCE_FENCE);
            }
            v.set(x, 4, 10, SPRUCE_FENCE);
        }
        for (int z = -16; z <= 10; z++) {
            if (z < -11 || z > -3) {
                v.set(-16, 4, z, SPRUCE_FENCE);
                v.set( 16, 4, z, SPRUCE_FENCE);
            }
        }
        // Veranda corner & stair lanterns
        for (int x : new int[]{-16, -11, -6, 6, 11, 16}) {
            v.set(x, 4, -16, DARK_OAK_LOG);
            v.set(x, 5, -16, LANTERN_SIT);
        }

        // 3. Central Sanctuary Hall Walls & Glowing Shoji Paper Screens (x = -12..+12, z = -12..+6, y = 4..11)
        for (int y = 4; y <= 11; y++) {
            for (int x = -12; x <= 12; x++) {
                // Front facade (z = -12): grand open doorway at x = -3..+3, y = 4..8; glowing shoji flanks!
                boolean isPillar = (Math.abs(x) == 12 || Math.abs(x) == 8 || Math.abs(x) == 4);
                if (isPillar) {
                    v.set(x, y, -12, DARK_OAK_LOG);
                    v.set(x, y,   6, DARK_OAK_LOG);
                } else if (Math.abs(x) <= 3 && y <= 8) {
                    // Open grand sanctuary entrance
                    if (y == 8) v.set(x, y, -12, DARK_OAK_SLAB_TOP);
                } else if (y == 4 || y == 10 || y == 11) {
                    v.set(x, y, -12, DARK_OAK_PLANKS);
                    v.set(x, y,   6, DARK_OAK_PLANKS);
                } else {
                    // Warm glowing shoji window panel
                    v.set(x, y, -11, FROGLIGHT);
                    v.set(x, y, -12, shojiTrapdoor(Direction.NORTH));
                    v.set(x, y,   5, FROGLIGHT);
                    v.set(x, y,   6, shojiTrapdoor(Direction.SOUTH));
                }
            }
            for (int z = -11; z <= 5; z++) {
                boolean isPillar = (z == -8 || z == -4 || z == 0 || z == 4);
                if (isPillar) {
                    v.set(-12, y, z, DARK_OAK_LOG);
                    v.set( 12, y, z, DARK_OAK_LOG);
                } else if (y == 4 || y == 10 || y == 11) {
                    v.set(-12, y, z, DARK_OAK_PLANKS);
                    v.set( 12, y, z, DARK_OAK_PLANKS);
                } else {
                    v.set(-11, y, z, FROGLIGHT);
                    v.set(-12, y, z, shojiTrapdoor(Direction.WEST));
                    v.set( 11, y, z, FROGLIGHT);
                    v.set( 12, y, z, shojiTrapdoor(Direction.EAST));
                }
            }
        }
        // Warm glowing interior sanctuary altar visible through the open doorway!
        for (int z = -15; z <= 3; z++) {
            for (int x = -2; x <= 2; x++) {
                v.set(x, 3, z, RED_WOOL);
            }
        }
        for (int x = -3; x <= 3; x++) {
            v.set(x, 4, 2, DARK_OAK_PLANKS);
            v.set(x, 5, 3, FROGLIGHT);
            v.set(x, 6, 3, FROGLIGHT);
            v.set(x, 7, 3, FROGLIGHT);
        }
        v.set(0, 5, 2, GOLD_BLOCK);
        v.set(-2, 5, 2, LANTERN_SIT);
        v.set( 2, 5, 2, LANTERN_SIT);
        // Hanging lanterns under front veranda doorway eaves
        for (int x : new int[]{-9, -5, 0, 5, 9}) {
            v.set(x, 10, -14, CHAIN);
            v.set(x, 9, -14, LANTERN_HANG);
        }

        // 4. Lower Sweeping Curved Deepslate-Tile Roof (y = 11..20, wide dramatic overhang!)
        buildCurvedTieredRoof(v, 0, -3, 18, 14, 11, 9, false);

        // 5. Upper Clerestory Story (x = -9..+9, z = -9..+3, y = 20..25) with warm glowing frieze
        for (int y = 20; y <= 25; y++) {
            for (int x = -9; x <= 9; x++) {
                boolean p = (Math.abs(x) == 9 || Math.abs(x) == 5 || Math.abs(x) == 1);
                if (p || y == 20 || y == 25) {
                    v.set(x, y, -9, DARK_OAK_LOG);
                    v.set(x, y,  3, DARK_OAK_LOG);
                } else {
                    v.set(x, y, -8, FROGLIGHT);
                    v.set(x, y, -9, shojiTrapdoor(Direction.NORTH));
                    v.set(x, y,  2, FROGLIGHT);
                    v.set(x, y,  3, shojiTrapdoor(Direction.SOUTH));
                }
            }
            for (int z = -8; z <= 2; z++) {
                boolean p = (z == -5 || z == -1);
                if (p || y == 20 || y == 25) {
                    v.set(-9, y, z, DARK_OAK_LOG);
                    v.set( 9, y, z, DARK_OAK_LOG);
                } else {
                    v.set(-8, y, z, FROGLIGHT);
                    v.set(-9, y, z, shojiTrapdoor(Direction.WEST));
                    v.set( 8, y, z, FROGLIGHT);
                    v.set( 9, y, z, shojiTrapdoor(Direction.EAST));
                }
            }
        }

        // 6. Upper Grand Sweeping Peak Roof (y = 25..37 -> ridge top at y = 38.0 matching DomainShape.ROOF!)
        buildCurvedTieredRoof(v, 0, -3, 14, 10, 25, 11, true);
        // Ornamental ridge beam & golden shachihoko/finials peaking cleanly at y = 37
        for (int x = -6; x <= 6; x++) {
            v.set(x, 36, -3, DEEPSLATE_TILES);
            v.set(x, 37, -3, (Math.abs(x) == 6 || x == 0) ? GOLD_BLOCK : TILE_SLAB_BOT);
        }
        // Subtle front triangular gable accent (chidori-hafu) above central entrance
        for (int step = 0; step <= 4; step++) {
            int y = 13 + step;
            int hw = 5 - step;
            for (int x = -hw; x <= hw; x++) {
                v.set(x, y, -17, (Math.abs(x) == hw) ? DEEPSLATE_TILES : DARK_OAK_PLANKS);
                v.set(x, y, -18, (Math.abs(x) == hw) ? TILE_SLAB_BOT : (step == 1 && Math.abs(x) <= 2 ? FROGLIGHT : DARK_OAK_SLAB_TOP));
            }
        }
        v.set(0, 18, -18, GOLD_BLOCK);

        // 7. Left & Right Lakeside Stilt Corridors (回廊: x = ±17..±26, z = -11..-3)
        for (int side : new int[]{-1, 1}) {
            int xMin = side < 0 ? -26 : 17;
            int xMax = side < 0 ? -17 : 26;
            buildStiltDeck(v, xMin, xMax, -11, -3, 3);
            for (int x = xMin; x <= xMax; x++) {
                boolean bayPost = (Math.abs(x) == 19 || Math.abs(x) == 23 || Math.abs(x) == 26);
                v.set(x, 4, -11, bayPost ? DARK_OAK_LOG : SPRUCE_FENCE);
                if (bayPost) {
                    for (int y = 4; y <= 9; y++) {
                        v.set(x, y, -11, DARK_OAK_LOG);
                        v.set(x, y, -3, DARK_OAK_LOG);
                    }
                    v.set(x, 8, -12, CHAIN);
                    v.set(x, 7, -12, LANTERN_HANG);
                }
                // Warm back shoji corridor wall (z = -3)
                for (int y = 4; y <= 9; y++) {
                    if (bayPost || y == 4 || y == 9) {
                        v.set(x, y, -3, DARK_OAK_PLANKS);
                    } else {
                        v.set(x, y, -4, FROGLIGHT);
                        v.set(x, y, -3, shojiTrapdoor(Direction.SOUTH));
                    }
                }
            }
            // Pitched corridor tile roof (y = 9..13)
            for (int x = xMin; x <= xMax; x++) {
                v.set(x, 9, -12, TILE_SLAB_TOP);
                v.set(x, 10, -11, tileStairs(Direction.SOUTH, Half.BOTTOM));
                v.set(x, 11, -10, tileStairs(Direction.SOUTH, Half.BOTTOM));
                v.set(x, 12, -9, tileStairs(Direction.SOUTH, Half.BOTTOM));
                v.set(x, 12, -8, DEEPSLATE_TILES);
                v.set(x, 13, -7, DEEPSLATE_TILES);
                v.set(x, 12, -6, DEEPSLATE_TILES);
                v.set(x, 12, -5, tileStairs(Direction.NORTH, Half.BOTTOM));
                v.set(x, 11, -4, tileStairs(Direction.NORTH, Half.BOTTOM));
                v.set(x, 10, -3, tileStairs(Direction.NORTH, Half.BOTTOM));
                v.set(x, 9, -2, TILE_SLAB_TOP);
            }
        }

        // 8. Left & Right Lakeside Wing Pavilions (翼亭: centered at x = ±32, z = -7)
        for (int side : new int[]{-1, 1}) {
            int cx = side * 32;
            buildWingPavilion(v, cx, -7);
        }

        // 9. Soft Pink Cherry Blossom Trees Framing Behind the Shrine Wings (safely inside r=126 boundary!)
        buildBackShrineCherry(v, -23, 8, 901);
        buildBackShrineCherry(v,  23, 8, 902);
    }

    private static void buildStiltDeck(VoxelScene v, int x0, int x1, int z0, int z1, int deckY) {
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                boolean border = (x == x0 || x == x1 || z == z0 || z == z1);
                v.set(x, deckY, z, border ? DARK_OAK_PLANKS : SPRUCE_PLANKS);
                v.set(x, deckY - 1, z, border ? DARK_OAK_SLAB_TOP : SPRUCE_SLAB_TOP);
                // Dense rhythmic Miyajima-style timber water stilts descending into the lake (y = -4..deckY-1)
                if ((Math.abs(x - x0) % 3 == 0 || x == x1) && (Math.abs(z - z0) % 4 == 0 || z == z1)) {
                    for (int y = -4; y <= deckY - 1; y++) {
                        v.set(x, y, z, DARK_OAK_LOG);
                    }
                }
            }
        }
    }

    private static void buildWingPavilion(VoxelScene v, int cx, int cz) {
        buildStiltDeck(v, cx - 6, cx + 6, cz - 6, cz + 6, 3);
        for (int x = cx - 6; x <= cx + 6; x++) {
            v.set(x, 4, cz - 6, SPRUCE_FENCE);
            v.set(x, 4, cz + 6, SPRUCE_FENCE);
        }
        for (int z = cz - 6; z <= cz + 6; z++) {
            if (cx < 0 && z >= -10 && z <= -4) {
                v.set(cx - 6, 4, z, SPRUCE_FENCE);
            } else if (cx > 0 && z >= -10 && z <= -4) {
                v.set(cx + 6, 4, z, SPRUCE_FENCE);
            } else {
                v.set(cx - 6, 4, z, SPRUCE_FENCE);
                v.set(cx + 6, 4, z, SPRUCE_FENCE);
            }
        }
        for (int dx : new int[]{-6, 6}) {
            v.set(cx + dx, 4, cz - 6, DARK_OAK_LOG);
            v.set(cx + dx, 5, cz - 6, LANTERN_SIT);
        }

        // Pavilion glowing shoji walls (radius 4, y = 4..9)
        for (int y = 4; y <= 9; y++) {
            for (int dx = -4; dx <= 4; dx++) {
                boolean p = Math.abs(dx) == 4 || dx == 0;
                for (int dz : new int[]{-4, 4}) {
                    if (p || y == 4 || y == 9) {
                        v.set(cx + dx, y, cz + dz, DARK_OAK_LOG);
                    } else {
                        v.set(cx + dx, y, cz + (dz < 0 ? -3 : 3), FROGLIGHT);
                        v.set(cx + dx, y, cz + dz, shojiTrapdoor(dz < 0 ? Direction.NORTH : Direction.SOUTH));
                    }
                }
            }
            for (int dz = -3; dz <= 3; dz++) {
                boolean p = dz == 0;
                for (int dx : new int[]{-4, 4}) {
                    if (p || y == 4 || y == 9) {
                        v.set(cx + dx, y, cz + dz, DARK_OAK_LOG);
                    } else {
                        v.set(cx + (dx < 0 ? -3 : 3), y, cz + dz, FROGLIGHT);
                        v.set(cx + dx, y, cz + dz, shojiTrapdoor(dx < 0 ? Direction.WEST : Direction.EAST));
                    }
                }
            }
        }
        // Hanging corner lanterns
        for (int dx : new int[]{-6, 6}) {
            v.set(cx + dx, 9, cz - 6, CHAIN);
            v.set(cx + dx, 8, cz - 6, LANTERN_HANG);
        }
        // Sweeping upturned roof (y = 10..17) + golden finial
        buildCurvedTieredRoof(v, cx, cz, 8, 8, 10, 7, true);
        v.set(cx, 17, cz, DEEPSLATE_TILES);
        v.set(cx, 18, cz, GOLD_BLOCK);
    }

    /**
     * Builds a sweeping Japanese upturned hip-and-gable roof using real {@code deepslate_tile_stairs},
     * {@code deepslate_tile_slab}, and exposed dark timber soffits.
     */
    private static void buildCurvedTieredRoof(VoxelScene v, int cx, int cz, int halfW, int halfD,
                                              int baseY, int layers, boolean capPeak) {
        for (int i = 0; i < layers; i++) {
            int hw = Math.max(1, halfW - i);
            int hd = Math.max(1, halfD - i);
            // Steeper curve toward the upper ridge (authentic Japanese irimoya sweep)
            int y = baseY + i + (i >= layers - 3 ? 1 : 0);
            for (int dz = -hd; dz <= hd; dz++) {
                for (int dx = -hw; dx <= hw; dx++) {
                    boolean edgeX = Math.abs(dx) == hw;
                    boolean edgeZ = Math.abs(dz) == hd;
                    boolean nearCorner = (Math.abs(dx) >= hw - 1 && Math.abs(dz) >= hd - 1);
                    if (!edgeX && !edgeZ) {
                        // Solid dark inner roof core so no sky leaks from below
                        if (i == 0) v.set(cx + dx, y, cz + dz, DARK_OAK_PLANKS);
                        continue;
                    }
                    // Dramatic upturned corner eaves on lower layers
                    int lift = (i <= 2 && nearCorner) ? 1 : 0;
                    int ry = y + lift;
                    BlockState state;
                    if (edgeX && edgeZ) {
                        state = (i == 0) ? TILE_SLAB_TOP : DEEPSLATE_TILES;
                        if (i == 0) {
                            v.set(cx + dx, ry + 1, cz + dz, TILE_SLAB_BOT);
                        }
                    } else if (edgeZ) {
                        state = tileStairs(dz < 0 ? Direction.SOUTH : Direction.NORTH, Half.BOTTOM);
                    } else {
                        state = tileStairs(dx < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM);
                    }
                    v.set(cx + dx, ry, cz + dz, state);
                    // Solid watertight backing under steeper layers & upturned corner eaves
                    if (lift > 0 || i >= layers - 3) {
                        v.setIfAir(cx + dx, ry - 1, cz + dz, DEEPSLATE_TILES);
                    }
                    // Exposed warm wood soffit under the outer eaves
                    if (i == 0 && lift == 0) {
                        v.set(cx + dx, ry - 1, cz + dz, DARK_OAK_SLAB_TOP);
                    }
                }
            }
        }
        if (capPeak) {
            int topY = baseY + layers + 1;
            int remW = Math.max(0, halfW - layers);
            int remD = Math.max(0, halfD - layers);
            for (int dz = -remD; dz <= remD; dz++) {
                for (int dx = -remW; dx <= remW; dx++) {
                    v.set(cx + dx, topY - 1, cz + dz, DEEPSLATE_TILES);
                    v.set(cx + dx, topY, cz + dz, TILE_SLAB_BOT);
                }
            }
        }
    }

    private static void buildBackShrineCherry(VoxelScene v, int cx, int cz, int seed) {
        // Modest rocky islet tucked behind the shrine corridors
        for (int dz = -4; dz <= 4; dz++) {
            for (int dx = -4; dx <= 4; dx++) {
                double d = Math.hypot(dx, dz);
                if (d <= 4.3) {
                    int h = d < 2.2 ? 2 : 1;
                    for (int y = -3; y <= h; y++) {
                        v.set(cx + dx, y, cz + dz, y == h ? MOSS : MOSSY_COBBLE);
                    }
                }
            }
        }
        // Sturdy trunk rising to y = 11
        for (int y = 2; y <= 11; y++) {
            v.set(cx, y, cz, CHERRY_LOG);
            if (y <= 5) {
                v.set(cx + 1, y, cz, CHERRY_LOG);
                v.set(cx, y, cz + 1, CHERRY_LOG);
            }
        }
        // Soft lush cherry cloud peeking cleanly over the corridor & wing pavilions
        int[][] lobes = {
                {0, 14, 0, 6}, {-4, 12, -2, 5}, {4, 12, -2, 5},
                {-3, 13, 3, 5}, {3, 13, 3, 5}, {0, 16, 0, 4}
        };
        for (int[] l : lobes) {
            placeCherryLobe(v, cx + l[0], l[1], cz + l[2], l[3], l[3] - 1, seed + l[0] * 7);
        }
        v.set(cx, 13, cz, FROGLIGHT);
        v.set(cx - 3, 12, cz - 1, FROGLIGHT);
        v.set(cx + 3, 12, cz - 1, FROGLIGHT);
    }

    // ==================== HERO GIANT WEEPING CHERRY BLOSSOM ISLANDS ====================

    private static void buildCherryIsland(VoxelScene v, int cx, int cz, int islandR, int treeH, boolean leftSide, int seed) {
        // 1. Organic mossy rocky terrace rising naturally from underwater (y = -3) to crown (y = 5).
        for (int dz = -islandR - 1; dz <= islandR + 1; dz++) {
            for (int dx = -islandR - 1; dx <= islandR + 1; dx++) {
                double ang = Math.atan2(dz, dx);
                double edgeNoise = 1.0 + 0.16 * Math.sin(ang * 3.0 + seed) + 0.11 * Math.cos(ang * 5.0 - seed * 0.7);
                double dist = Math.hypot(dx, dz) / (islandR * edgeNoise);
                if (dist > 1.0) continue;
                int topY = (int) Math.round(5.0 * Math.pow(1.0 - dist * dist, 0.85));
                for (int y = -3; y <= topY; y++) {
                    double h = hash(cx + dx, y, cz + dz);
                    BlockState st;
                    if (y == topY && topY >= 1) {
                        st = h < 0.55 ? MOSS : (h < 0.88 ? GRASS : MOSSY_COBBLE);
                    } else if (y >= topY - 1) {
                        st = h < 0.55 ? MOSSY_COBBLE : COBBLESTONE;
                    } else {
                        st = h < 0.65 ? COBBLED_DEEPSLATE : DEEPSLATE_BRICKS;
                    }
                    v.set(cx + dx, y, cz + dz, st);
                }
                // Scatter fallen pink petals & azalea bushes across the grassy island slopes
                if (topY >= 1 && dist > 0.32 && dist < 0.92) {
                    double h = hash(cx + dx * 3, topY, cz + dz * 5);
                    if (h < 0.18) {
                        Direction d = Direction.from2DDataValue((int) (h * 40) & 3);
                        v.setIfAir(cx + dx, topY + 1, cz + dz, pinkPetals(1 + (int) (h * 20) % 4, d));
                    } else if (h > 0.94 && dist > 0.55) {
                        v.setIfAir(cx + dx, topY + 1, cz + dz, FLOWERING_AZALEA);
                    }
                }
            }
        }

        // 2. Quiet nested mini-torii on the inner grassy flank under the giant cherry canopy (just like Image 2!).
        int inward = leftSide ? 1 : -1;
        int tx = cx + inward * 6;
        int tz = cz - 2;
        buildMiniIslandTorii(v, tx, 2, tz);

        // 3. Colossal Gnarled Cherry Trunk & Sweeping Multi-Bough Frame (y = 3..treeH-6).
        int baseY = 4;
        for (int y = baseY; y <= baseY + 11; y++) {
            double frac = (y - baseY) / 11.0;
            int leanX = (int) Math.round(inward * Math.sin(frac * Math.PI * 0.7) * 1.4);
            int trunkR = (y <= baseY + 2) ? 2 : 1;
            for (int dx = -trunkR; dx <= trunkR; dx++) {
                for (int dz = -trunkR; dz <= trunkR; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= trunkR + (y <= baseY + 1 ? 1 : 0)) {
                        v.set(cx + leanX + dx, y, cz + dz, (dx == 0 && dz == 0) ? CHERRY_LOG : CHERRY_WOOD);
                    }
                }
            }
        }
        // Flared roots gripping the mossy rocks
        int[][] roots = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}, {-2, -2}, {2, 2}, {-2, 2}, {2, -2}};
        for (int[] r : roots) {
            v.set(cx + r[0], baseY + 1, cz + r[1], CHERRY_WOOD);
            v.set(cx + r[0], baseY, cz + r[1], CHERRY_WOOD);
            v.set(cx + r[0], baseY - 1, cz + r[1], CHERRY_WOOD);
        }

        // 6 sweeping major branches fanning outward into the wide majestic cherry crown
        int[][] branches = {
                {-10, treeH - 7,  -4},
                { 10, treeH - 7,  -4},
                { -9, treeH - 8,   6},
                {  9, treeH - 8,   6},
                {  0, treeH - 6, -10},
                {  0, treeH - 6,   9},
                {  0, treeH - 2,   0}
        };
        for (int bIdx = 0; bIdx < branches.length; bIdx++) {
            int[] br = branches[bIdx];
            drawWoodBranch(v, cx, baseY + 10, cz, cx + br[0], br[1], cz + br[2]);
            // Billowing lush cherry leaf clusters crowning every bough!
            int lobeR = (bIdx == branches.length - 1) ? 7 : 6;
            int lobeH = (bIdx == branches.length - 1) ? 5 : 4;
            placeCherryLobe(v, cx + br[0], br[1] + 2, cz + br[2], lobeR, lobeH, seed + bIdx * 31);
            // Secondary outer lower puffs for rich layered volume
            placeCherryLobe(v, cx + (int) (br[0] * 1.18), br[1], cz + (int) (br[2] * 1.18), 5, 3, seed + bIdx * 53);

            // Concealed warm golden lantern/froglight cores glowing softly from INSIDE the pink leaves!
            v.set(cx + br[0], br[1] + 1, cz + br[2], (bIdx % 2 == 0) ? FROGLIGHT : SHROOMLIGHT);
            v.set(cx + br[0] / 2, br[1], cz + br[2] / 2, FROGLIGHT);
        }
        // Grand central upper canopy dome
        placeCherryLobe(v, cx, treeH, cz, 8, 5, seed + 999);
        v.set(cx, treeH - 1, cz, FROGLIGHT);

        // 4. Long Graceful Weeping Cherry Leaf Curtains & Hanging Chain Lanterns!
        int canopyR = 14;
        for (int i = 0; i < 42; i++) {
            double ang = i * (2.0 * Math.PI / 42.0) + seed * 0.13;
            double h1 = hash(i, seed, 11);
            double h2 = hash(i, seed, 29);
            double rad = 6.5 + h1 * (canopyR - 5.5);
            int wx = cx + (int) Math.round(Math.cos(ang) * rad);
            int wz = cz + (int) Math.round(Math.sin(ang) * rad);
            int topY = treeH - 6 - (int) (h2 * 3);
            int dropLen = 5 + (int) (hash(wx, wz, seed) * 8);
            int minDropY = Math.max(6, topY - dropLen);
            for (int y = topY; y >= minDropY; y--) {
                v.setIfAir(wx, y, wz, CHERRY_LEAVES);
                if (y > minDropY + 2 && h1 > 0.52) {
                    v.setIfAir(wx + (wx > cx ? -1 : 1), y, wz, CHERRY_LEAVES);
                }
            }
            // Hanging chain + warm glowing lantern dangling beneath every 3rd weeping vine!
            if (i % 3 == 0) {
                int lx = cx + (int) Math.round(Math.cos(ang + 0.08) * (rad - 1.5));
                int lz = cz + (int) Math.round(Math.sin(ang + 0.08) * (rad - 1.5));
                int chainTop = treeH - 6;
                int chainLen = 3 + (int) (h2 * 5);
                for (int c = 0; c < chainLen; c++) {
                    v.setIfAir(lx, chainTop - c, lz, CHAIN);
                }
                v.set(lx, chainTop - chainLen, lz, LANTERN_HANG);
            }
        }
    }

    private static void buildMiniIslandTorii(VoxelScene v, int cx, int baseY, int cz) {
        for (int side : new int[]{-2, 2}) {
            v.set(cx + side, baseY, cz, POLISHED_DEEPSLATE);
            for (int y = baseY + 1; y <= baseY + 5; y++) {
                v.set(cx + side, y, cz, STRIPPED_MANGROVE);
            }
        }
        for (int x = cx - 3; x <= cx + 3; x++) {
            v.set(x, baseY + 4, cz, MANGROVE_PLANKS);
            v.set(x, baseY + 5, cz, DEEPSLATE_TILES);
        }
        v.set(cx - 4, baseY + 6, cz, TILE_SLAB_BOT);
        v.set(cx + 4, baseY + 6, cz, TILE_SLAB_BOT);
        v.set(cx, baseY + 4, cz - 1, LANTERN_HANG);
    }

    /** Closer smaller weeping cherry islet (y = -2..11) framing the bridge foreground. */
    private static void buildSmallCherryIslet(VoxelScene v, int cx, int cz, int seed) {
        // Low mossy islet
        for (int dz = -5; dz <= 5; dz++) {
            for (int dx = -5; dx <= 5; dx++) {
                double d = Math.hypot(dx, dz) / 4.8;
                if (d > 1.0) continue;
                int topY = d < 0.55 ? 1 : 0;
                for (int y = -2; y <= topY; y++) {
                    double h = hash(cx + dx, y, cz + dz);
                    v.set(cx + dx, y, cz + dz, (y == topY) ? (h < 0.65 ? MOSS : GRASS) : MOSSY_COBBLE);
                }
                if (topY >= 0 && d > 0.45 && hash(dx, cz, seed) < 0.25) {
                    v.setIfAir(cx + dx, topY + 1, cz + dz, pinkPetals(3, Direction.NORTH));
                }
            }
        }
        // Charming gnarled trunk
        for (int y = 1; y <= 6; y++) {
            v.set(cx, y, cz, CHERRY_LOG);
            if (y <= 3) v.set(cx + (cx < 0 ? 1 : -1), y, cz, CHERRY_WOOD);
        }
        // Umbrella-like weeping pink cherry canopy with long drooping leaf curtains
        placeCherryLobe(v, cx, 8, cz, 5, 3, seed + 17);
        placeCherryLobe(v, cx - 2, 7, cz + 1, 3, 2, seed + 29);
        placeCherryLobe(v, cx + 2, 7, cz - 1, 3, 2, seed + 41);
        v.set(cx, 7, cz, FROGLIGHT);

        for (int i = 0; i < 16; i++) {
            double ang = i * (2.0 * Math.PI / 16.0);
            int wx = cx + (int) Math.round(Math.cos(ang) * 4.5);
            int wz = cz + (int) Math.round(Math.sin(ang) * 4.5);
            int drop = 3 + (int) (hash(wx, wz, seed) * 3);
            for (int y = 6; y >= Math.max(2, 6 - drop); y--) {
                v.setIfAir(wx, y, wz, CHERRY_LEAVES);
            }
        }
        // Seated warm stone lantern at the water's edge
        int lx = cx + (cx < 0 ? 3 : -3);
        v.set(lx, 1, cz - 2, POLISHED_DEEPSLATE);
        v.set(lx, 2, cz - 2, LANTERN_SIT);
    }

    private static void drawWoodBranch(VoxelScene v, int x0, int y0, int z0, int x1, int y1, int z1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
        if (steps == 0) return;
        for (int s = 0; s <= steps; s++) {
            double t = s / (double) steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t + Math.sin(t * Math.PI) * 1.4);
            int z = (int) Math.round(z0 + (z1 - z0) * t);
            v.set(x, y, z, CHERRY_WOOD);
            if (s < steps * 0.55) {
                v.set(x, y - 1, z, CHERRY_WOOD);
            }
        }
    }

    private static void placeCherryLobe(VoxelScene v, int cx, int cy, int cz, int rx, int ry, int seed) {
        for (int dy = -ry; dy <= ry; dy++) {
            for (int dz = -rx; dz <= rx; dz++) {
                for (int dx = -rx; dx <= rx; dx++) {
                    double nx = dx / (double) rx;
                    double ny = dy / (double) Math.max(1, ry);
                    double nz = dz / (double) rx;
                    double d2 = nx * nx + ny * ny * 1.18 + nz * nz;
                    double h = hash(cx + dx, cy + dy, cz + dz + seed);
                    if (d2 <= 0.88 + (h - 0.5) * 0.34) {
                        // Organic air pockets near outer rim for realistic airy leaf silhouettes
                        if (d2 > 0.72 && h < 0.24) continue;
                        BlockState leaf = (h > 0.94 && dy >= 0) ? AZALEA_LEAVES : CHERRY_LEAVES;
                        v.setIfAir(cx + dx, cy + dy, cz + dz, leaf);
                    }
                }
            }
        }
    }

    private static void scatterLilyPads(VoxelScene v, int cx, int cz, int rad, int seed) {
        for (int i = 0; i < 18; i++) {
            double ang = i * 2.39996 + seed;
            double h = hash(i, seed, 77);
            double r = rad * (0.68 + 0.55 * h);
            int x = cx + (int) Math.round(Math.cos(ang) * r);
            int z = cz + (int) Math.round(Math.sin(ang) * r);
            if (Math.abs(x) < 7 && z >= -2 && z <= 84) continue;
            if (v.get(x, 0, z).isAir() && v.get(x, -1, z).isAir()) {
                v.set(x, 0, z, LILY_PAD);
            }
        }
    }
}
