package stellar.domain.client;

import com.mojang.blaze3d.vertex.*;
import java.util.function.Consumer;

/**
 * Procedural static VBO builders for the Astral Shrine domain.
 * Lit architecture uses POSITION_COLOR_NORMAL with baked AO and emissive tag encoded in alpha:
 *   MAT_LIT (255) = standard lit surface, MAT_GILT (249) = gilded gold accent, MAT_GLOW (240) = emissive.
 */
final class ShrineMesh {
    private static final int MAT_LIT = 255;
    private static final int MAT_GILT = 249;
    private static final int MAT_GLOW = 240;

    private static final int INK = 0x222030;
    private static final int TILE = 0x3a3754;
    private static final int TILE_LIGHT = 0x524c6b;
    private static final int TILE_DARK = 0x2a2740;
    private static final int GOLD = 0xf2c36b;
    private static final int GOLD_BRIGHT = 0xffdd8e;
    private static final int LACQUER = 0xb93e2e;
    private static final int LACQUER_DARK = 0x872922;
    private static final int WOOD = 0x54312d;
    private static final int WOOD_LIGHT = 0x76483e;
    private static final int IVORY = 0xf5dfb8;
    private static final int LANTERN_GLOW = 0xffcf7e;
    private static final int STONE = 0x767082;
    private static final int STONE_LIGHT = 0x9990a3;
    private static final int STONE_DARK = 0x545060;
    private static final int MOSS_STONE = 0x4b5c5b;
    private static final int ROPE = 0xc9a36a;
    private static final int SHIDE = 0xf7f2ee;
    private static final int BARK = 0x3b2628;
    private static final int BAMBOO = 0x9c8856;
    private static final int BAMBOO_DARK = 0x6f5f3a;
    private static final int CUSHION = 0x9e2f38;
    private static final int[] SAKURA = {0xf4a8c4, 0xf9bfd4, 0xe88eb0, 0xfdd8e5};
    private static final int[] OMAMORI = {0xffd47e, 0xf9a2c4, 0xc89eff, 0xff8a7a};

    private final BufferBuilder b;
    private final boolean lit;
    private double tx, ty, tz, cosY = 1, sinY = 0, sc = 1;

    private ShrineMesh(BufferBuilder b, boolean lit) {
        this.b = b;
        this.lit = lit;
    }

    static VertexBuffer bake(Consumer<ShrineMesh> draw) {
        var builder = new BufferBuilder(16384);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        draw.accept(new ShrineMesh(builder, false));
        return upload(builder);
    }

    static VertexBuffer bakeLit(Consumer<ShrineMesh> draw) {
        var builder = new BufferBuilder(65536);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        draw.accept(new ShrineMesh(builder, true));
        return upload(builder);
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        var mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        mesh.upload(builder.end());
        VertexBuffer.unbind();
        return mesh;
    }

    private void transform(double x, double y, double z, double rotY, double scale) {
        this.tx = x; this.ty = y; this.tz = z;
        this.cosY = Math.cos(rotY); this.sinY = Math.sin(rotY);
        this.sc = scale;
    }

    private void resetTransform() {
        tx = ty = tz = 0; cosY = 1; sinY = 0; sc = 1;
    }

    private static int scaleColor(int rgb, double factor) {
        int r = Math.min(255, Math.max(0, (int) ((rgb >> 16 & 255) * factor)));
        int g = Math.min(255, Math.max(0, (int) ((rgb >> 8 & 255) * factor)));
        int bl = Math.min(255, Math.max(0, (int) ((rgb & 255) * factor)));
        return (r << 16) | (g << 8) | bl;
    }

    private static double hash(int n) {
        int x = n * 747796405 + 289133645;
        x = ((x >>> ((x >>> 28) + 4)) ^ x) * 277803737;
        return ((x ^ (x >>> 22)) & 0x7fffffff) / (double) 0x7fffffff;
    }

    private void emit(double x, double y, double z, int rgb, int alpha, float nx, float ny, float nz) {
        double rx = (x * cosY - z * sinY) * sc + tx;
        double ry = y * sc + ty;
        double rz = (x * sinY + z * cosY) * sc + tz;
        if (lit) {
            float rnx = (float) (nx * cosY - nz * sinY);
            float rnz = (float) (nx * sinY + nz * cosY);
            b.vertex(rx, ry, rz).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).normal(rnx, ny, rnz).endVertex();
        } else {
            b.vertex(rx, ry, rz).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).endVertex();
        }
    }

    void quad(double x0, double y0, double z0, double x1, double y1, double z1,
              double x2, double y2, double z2, double x3, double y3, double z3, int rgb, int alpha) {
        quadColors(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, rgb, rgb, rgb, rgb, alpha);
    }

    private void quadColors(double x0, double y0, double z0, double x1, double y1, double z1,
                            double x2, double y2, double z2, double x3, double y3, double z3,
                            int c0, int c1, int c2, int c3, int alpha) {
        double ux = x1 - x0, uy = y1 - y0, uz = z1 - z0;
        double vx = x2 - x0, vy = y2 - y0, vz = z2 - z0;
        double nx = uy * vz - uz * vy;
        double ny = uz * vx - ux * vz;
        double nz = ux * vy - uy * vx;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        float fnx = 0, fny = 1, fnz = 0;
        if (len > 1e-7) {
            fnx = (float) (nx / len);
            fny = (float) (ny / len);
            fnz = (float) (nz / len);
        }
        emit(x0, y0, z0, c0, alpha, fnx, fny, fnz);
        emit(x1, y1, z1, c1, alpha, fnx, fny, fnz);
        emit(x2, y2, z2, c2, alpha, fnx, fny, fnz);
        emit(x3, y3, z3, c3, alpha, fnx, fny, fnz);
    }

    private void box(double x, double y, double z, double X, double Y, double Z, int color) {
        boxAO(x, y, z, X, Y, Z, color, MAT_LIT, 0.88, 1.0);
    }

    private void boxMat(double x, double y, double z, double X, double Y, double Z, int color, int mat) {
        boxAO(x, y, z, X, Y, Z, color, mat, mat == MAT_GLOW ? 1.0 : 0.90, 1.0);
    }

    private void boxAO(double x, double y, double z, double X, double Y, double Z,
                       int color, int mat, double botAO, double topAO) {
        int cTop = scaleColor(color, topAO);
        int cBot = scaleColor(color, botAO);
        int cUnder = scaleColor(color, botAO * 0.78);
        // +Y top (CCW looking from +Y -> outward normal +Y)
        emit(x, Y, Z, cTop, mat, 0, 1, 0); emit(X, Y, Z, cTop, mat, 0, 1, 0);
        emit(X, Y, z, cTop, mat, 0, 1, 0); emit(x, Y, z, cTop, mat, 0, 1, 0);
        // -Y bottom (outward normal -Y)
        emit(x, y, z, cUnder, mat, 0, -1, 0); emit(X, y, z, cUnder, mat, 0, -1, 0);
        emit(X, y, Z, cUnder, mat, 0, -1, 0); emit(x, y, Z, cUnder, mat, 0, -1, 0);
        // -Z north
        emit(X, y, z, cBot, mat, 0, 0, -1); emit(x, y, z, cBot, mat, 0, 0, -1);
        emit(x, Y, z, cTop, mat, 0, 0, -1); emit(X, Y, z, cTop, mat, 0, 0, -1);
        // +Z south
        emit(x, y, Z, cBot, mat, 0, 0, 1); emit(X, y, Z, cBot, mat, 0, 0, 1);
        emit(X, Y, Z, cTop, mat, 0, 0, 1); emit(x, Y, Z, cTop, mat, 0, 0, 1);
        // -X west
        emit(x, y, z, cBot, mat, -1, 0, 0); emit(x, y, Z, cBot, mat, -1, 0, 0);
        emit(x, Y, Z, cTop, mat, -1, 0, 0); emit(x, Y, z, cTop, mat, -1, 0, 0);
        // +X east
        emit(X, y, Z, cBot, mat, 1, 0, 0); emit(X, y, z, cBot, mat, 1, 0, 0);
        emit(X, Y, z, cTop, mat, 1, 0, 0); emit(X, Y, Z, cTop, mat, 1, 0, 0);
    }

    private void shaft(double x, double z, double y, double top, double bottomR, double topR, int color) {
        shaftMat(x, z, y, top, bottomR, topR, 8, color, MAT_LIT, 0.78, 1.0);
    }

    private void shaftMat(double x, double z, double y, double top, double bottomR, double topR,
                          int sides, int color, int mat, double botAO, double topAO) {
        int cBot = scaleColor(color, botAO);
        int cTop = scaleColor(color, topAO);
        double slope = (bottomR - topR) / Math.max(0.001, top - y);
        double nLen = Math.hypot(1.0, slope);
        float ny = (float) (slope / nLen);
        float nr = (float) (1.0 / nLen);
        for (int i = 0; i < sides; i++) {
            double a = i * 2.0 * Math.PI / sides;
            double bAng = (i + 1) * 2.0 * Math.PI / sides;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float cb = (float) Math.cos(bAng), sb = (float) Math.sin(bAng);
            emit(x + bottomR * ca, y, z + bottomR * sa, cBot, mat, ca * nr, ny, sa * nr);
            emit(x + topR * ca, top, z + topR * sa, cTop, mat, ca * nr, ny, sa * nr);
            emit(x + topR * cb, top, z + topR * sb, cTop, mat, cb * nr, ny, sb * nr);
            emit(x + bottomR * cb, y, z + bottomR * sb, cBot, mat, cb * nr, ny, sb * nr);
        }
    }

    /** Ornate onion-shaped golden finial (giboshi) atop bridge and shrine posts. */
    private void giboshi(double x, double z, double y, double s) {
        shaftMat(x, z, y, y + 0.14 * s, 0.25 * s, 0.22 * s, 8, INK, MAT_LIT, 0.85, 1.0);
        shaftMat(x, z, y + 0.14 * s, y + 0.24 * s, 0.24 * s, 0.28 * s, 8, GOLD, MAT_GILT, 0.90, 1.0);
        shaftMat(x, z, y + 0.24 * s, y + 0.44 * s, 0.28 * s, 0.23 * s, 8, GOLD_BRIGHT, MAT_GILT, 0.94, 1.0);
        shaftMat(x, z, y + 0.44 * s, y + 0.68 * s, 0.23 * s, 0.03 * s, 8, GOLD_BRIGHT, MAT_GILT, 0.96, 1.0);
    }

    /** Classic Japanese stone lantern (Toro) with glowing firebox. */
    private void stoneLantern(double x, double z, double y, double s) {
        boxAO(x - 0.72 * s, y, z - 0.72 * s, x + 0.72 * s, y + 0.36 * s, z + 0.72 * s, STONE_DARK, MAT_LIT, 0.72, 0.92);
        shaftMat(x, z, y + 0.36 * s, y + 0.72 * s, 0.56 * s, 0.34 * s, 6, STONE, MAT_LIT, 0.80, 0.95);
        shaftMat(x, z, y + 0.72 * s, y + 2.05 * s, 0.26 * s, 0.22 * s, 6, STONE_LIGHT, MAT_LIT, 0.82, 0.98);
        shaftMat(x, z, y + 2.05 * s, y + 2.38 * s, 0.28 * s, 0.58 * s, 6, STONE, MAT_LIT, 0.84, 1.0);
        boxAO(x - 0.52 * s, y + 2.38 * s, z - 0.52 * s, x + 0.52 * s, y + 2.55 * s, z + 0.52 * s, STONE_LIGHT, MAT_LIT, 0.88, 1.0);
        // Warm glowing firebox with 4 stone corner posts.
        boxMat(x - 0.34 * s, y + 2.55 * s, z - 0.34 * s, x + 0.34 * s, y + 3.25 * s, z + 0.34 * s, LANTERN_GLOW, MAT_GLOW);
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                boxAO(x + sx * 0.34 * s - 0.07 * s, y + 2.55 * s, z + sz * 0.34 * s - 0.07 * s,
                      x + sx * 0.34 * s + 0.07 * s, y + 3.28 * s, z + sz * 0.34 * s + 0.07 * s, STONE_DARK, MAT_LIT, 0.85, 1.0);
            }
        }
        // Flared stone umbrella roof + jewel finial.
        shaftMat(x, z, y + 3.26 * s, y + 3.55 * s, 0.88 * s, 0.42 * s, 6, STONE, MAT_LIT, 0.76, 1.0);
        shaftMat(x, z, y + 3.55 * s, y + 3.82 * s, 0.42 * s, 0.14 * s, 6, STONE_LIGHT, MAT_LIT, 0.88, 1.0);
        shaftMat(x, z, y + 3.82 * s, y + 4.10 * s, 0.15 * s, 0.02 * s, 6, GOLD, MAT_GILT, 0.90, 1.0);
    }

    /** Hanging paper lantern with wooden ribs and warm glow. */
    private void hangingLantern(double x, double z, double top, double s) {
        boxMat(x - 0.06 * s, top - 0.85 * s, z - 0.06 * s, x + 0.06 * s, top, z + 0.06 * s, GOLD, MAT_GILT);
        shaftMat(x, z, top - 1.25 * s, top - 0.85 * s, 0.92 * s, 0.28 * s, 8, INK, MAT_LIT, 0.82, 1.0);
        shaftMat(x, z, top - 2.65 * s, top - 1.25 * s, 0.66 * s, 0.76 * s, 8, LANTERN_GLOW, MAT_GLOW, 0.95, 1.0);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, lx = x + 0.72 * s * Math.cos(a), lz = z + 0.72 * s * Math.sin(a);
            boxAO(lx - 0.05 * s, top - 2.65 * s, lz - 0.05 * s, lx + 0.05 * s, top - 1.25 * s, lz + 0.05 * s, WOOD, MAT_LIT, 0.85, 1.0);
        }
        shaftMat(x, z, top - 2.88 * s, top - 2.65 * s, 0.34 * s, 0.80 * s, 8, INK, MAT_LIT, 0.85, 1.0);
        boxAO(x - 0.09 * s, top - 3.45 * s, z - 0.09 * s, x + 0.09 * s, top - 2.85 * s, z + 0.09 * s, LACQUER, MAT_LIT, 0.82, 1.0);
    }

    /** Sculpted procedural sakura tree with branching trunk and layered pink canopy clusters. */
    private void sakuraTree(double cx, double cz, double baseY, double s, int seed) {
        // Flared root trunk + leaning upper trunk.
        shaftMat(cx, cz, baseY - 0.3, baseY + 2.2 * s, 0.82 * s, 0.56 * s, 7, BARK, MAT_LIT, 0.68, 0.92);
        double leanX = (hash(seed + 1) - 0.5) * 1.1 * s;
        double leanZ = (hash(seed + 2) - 0.5) * 1.1 * s;
        angledBeam(cx, baseY + 2.0 * s, cz, cx + leanX, baseY + 5.6 * s, cz + leanZ, 0.44 * s, BARK);
        // 5 spreading boughs + layered blossom clusters.
        for (int bIdx = 0; bIdx < 5; bIdx++) {
            double ang = (bIdx * 2.0 * Math.PI / 5.0) + hash(seed + 10 + bIdx) * 0.55;
            double reach = (2.6 + hash(seed + 20 + bIdx) * 2.2) * s;
            double by = baseY + (4.5 + hash(seed + 30 + bIdx) * 1.4) * s;
            double tipY = by + (1.4 + hash(seed + 40 + bIdx) * 1.8) * s;
            double tipX = cx + leanX * 0.75 + Math.cos(ang) * reach;
            double tipZ = cz + leanZ * 0.75 + Math.sin(ang) * reach;
            angledBeam(cx + leanX * 0.7, by, cz + leanZ * 0.7, tipX, tipY, tipZ, 0.24 * s, BARK);

            for (int c = 0; c < 7; c++) {
                int hKey = seed * 31 + bIdx * 13 + c;
                double ox = (hash(hKey + 1) - 0.5) * 3.1 * s;
                double oy = (hash(hKey + 2) - 0.35) * 2.0 * s;
                double oz = (hash(hKey + 3) - 0.5) * 3.1 * s;
                double rw = (0.72 + hash(hKey + 4) * 0.78) * s;
                double rh = (0.52 + hash(hKey + 5) * 0.55) * s;
                int col = SAKURA[(Math.abs(hKey) % SAKURA.length)];
                double aoBot = 0.72 + 0.16 * hash(hKey + 6);
                boxAO(tipX + ox - rw, tipY + oy - rh, tipZ + oz - rw,
                      tipX + ox + rw, tipY + oy + rh, tipZ + oz + rw, col, MAT_LIT, aoBot, 1.04);
            }
        }
        // Crown clusters at top of tree.
        for (int c = 0; c < 8; c++) {
            int hKey = seed * 53 + c * 7;
            double ox = (hash(hKey + 1) - 0.5) * 3.4 * s;
            double oy = (hash(hKey + 2) * 1.8) * s;
            double oz = (hash(hKey + 3) - 0.5) * 3.4 * s;
            double rw = (0.88 + hash(hKey + 4) * 0.70) * s;
            double rh = (0.58 + hash(hKey + 5) * 0.45) * s;
            int col = SAKURA[(Math.abs(hKey) % SAKURA.length)];
            boxAO(cx + leanX + ox - rw, baseY + 6.4 * s + oy - rh, cz + leanZ + oz - rw,
                  cx + leanX + ox + rw, baseY + 6.4 * s + oy + rh, cz + leanZ + oz + rw, col, MAT_LIT, 0.76, 1.05);
        }
    }

    /**
     * Colossal 42-48 block tall luminous Wish Sakura Tree bridging the ground shrine and high sky canopy,
     * with gnarled roots, soaring arching boughs, luminous weeping blossom vines, and clustered glowing Omamori curtains!
     */
    private void wishSakuraTree(double cx, double cz, double baseY, double inwardSign, int seed) {
        // Massive gnarled root buttresses gripping the stone island.
        for (int r = 0; r < 6; r++) {
            double ang = r * (Math.PI / 3.0) + hash(seed + r) * 0.4;
            angledBeam(cx + Math.cos(ang) * 4.2, baseY - 0.8, cz + Math.sin(ang) * 4.2,
                       cx + Math.cos(ang) * 1.1, baseY + 5.0, cz + Math.sin(ang) * 1.1, 0.95, BARK);
        }
        // Twisting monumental multi-segment trunk rising ~28 blocks and leaning gracefully inward.
        double p0x = cx, p0y = baseY, p0z = cz;
        double p1x = cx + inwardSign * 1.8, p1y = baseY + 11.0, p1z = cz - 1.2;
        double p2x = cx + inwardSign * 5.2, p2y = baseY + 23.0, p2z = cz - 2.6;
        double p3x = cx + inwardSign * 9.5, p3y = baseY + 34.0, p3z = cz - 1.8;
        angledBeam(p0x, p0y, p0z, p1x, p1y, p1z, 2.05, BARK);
        angledBeam(p1x, p1y, p1z, p2x, p2y, p2z, 1.55, BARK);
        angledBeam(p2x, p2y, p2z, p3x, p3y, p3z, 1.05, BARK);

        // 8 sweeping soaring boughs spanning wide and reaching upward to y ≈ 44..48!
        for (int bIdx = 0; bIdx < 8; bIdx++) {
            double fracH = bIdx / 7.0;
            double sx = bIdx < 3 ? p1x + (p2x - p1x) * (bIdx / 3.0) : p2x + (p3x - p2x) * ((bIdx - 3) / 4.0);
            double sy = bIdx < 3 ? p1y + 4.0 + bIdx * 3.5 : p2y + 2.5 + (bIdx - 3) * 2.8;
            double sz = bIdx < 3 ? p1z : p2z + (p3z - p2z) * ((bIdx - 3) / 4.0);
            double ang = (bIdx * 2.39996) + (inwardSign > 0 ? 0.3 : 2.8);
            double reach = 8.5 + hash(seed + 10 + bIdx) * 7.5;
            double lift = 5.0 + fracH * 8.5 + hash(seed + 20 + bIdx) * 3.5;
            double tx = sx + Math.cos(ang) * reach + inwardSign * 2.5;
            double ty = sy + lift;
            double tz = sz + Math.sin(ang) * reach;
            angledBeam(sx, sy, sz, tx, ty, tz, 0.56 - fracH * 0.16, BARK);

            // Lush layered pink sakura canopy clusters around each bough tip.
            for (int c = 0; c < 9; c++) {
                int hk = seed * 43 + bIdx * 17 + c;
                double ox = (hash(hk + 1) - 0.5) * 6.8;
                double oy = (hash(hk + 2) - 0.35) * 4.0;
                double oz = (hash(hk + 3) - 0.5) * 6.8;
                double rw = 1.65 + hash(hk + 4) * 1.55;
                double rh = 1.05 + hash(hk + 5) * 0.95;
                int col = SAKURA[Math.abs(hk) % SAKURA.length];
                int mat = (c == 0 && bIdx >= 4) ? MAT_GILT : MAT_LIT;
                boxAO(tx + ox - rw, ty + oy - rh, tz + oz - rw,
                      tx + ox + rw, ty + oy + rh, tz + oz + rw, col, mat, 0.72, 1.06);
            }

            // Luminous hanging weeping blossom vines + clustered glowing Omamori charm curtains!
            for (int v = 0; v < 4; v++) {
                int hk = seed * 71 + bIdx * 11 + v;
                double vx = tx + (hash(hk + 1) - 0.5) * 5.2;
                double vz = tz + (hash(hk + 2) - 0.5) * 5.2;
                double vyTop = ty - 0.6;
                double vineLen = 5.5 + hash(hk + 3) * 8.5;
                // Slender glowing blossom tendril descending smoothly.
                int segs = 5;
                for (int sIdx = 0; sIdx < segs; sIdx++) {
                    double yA = vyTop - (sIdx * vineLen / segs);
                    double yB = vyTop - ((sIdx + 1) * vineLen / segs);
                    double r = 0.16 - sIdx * 0.02;
                    int vCol = (sIdx == segs - 1) ? 0xffe4f4 : SAKURA[(bIdx + v + sIdx) % SAKURA.length];
                    boxMat(vx - r, yB, vz - r, vx + r, yA, vz + r, vCol, sIdx >= segs - 2 ? MAT_GLOW : MAT_GILT);
                }
                // Clustered glowing Omamori / Ema charm tag dangling at lower boughs!
                if (bIdx < 5 && v < 2) {
                    double oy = vyTop - vineLen * 0.68;
                    int oCol = OMAMORI[Math.abs(hk) % OMAMORI.length];
                    boxMat(vx - 0.24, oy - 0.72, vz - 0.08, vx + 0.24, oy, vz + 0.08, oCol, MAT_GLOW);
                    boxMat(vx - 0.28, oy - 0.12, vz - 0.10, vx + 0.28, oy + 0.05, vz + 0.10, GOLD, MAT_GILT);
                }
            }
        }
        // High luminous blossom crown reaching upward toward the celestial clock!
        for (int c = 0; c < 12; c++) {
            int hk = seed * 97 + c * 9;
            double ox = (hash(hk + 1) - 0.5) * 9.5;
            double oy = hash(hk + 2) * 6.5;
            double oz = (hash(hk + 3) - 0.5) * 9.5;
            double rw = 1.9 + hash(hk + 4) * 1.6;
            double rh = 1.15 + hash(hk + 5) * 0.95;
            boxAO(p3x + ox - rw, p3y + 3.5 + oy - rh, p3z + oz - rw,
                  p3x + ox + rw, p3y + 3.5 + oy + rh, p3z + oz + rw,
                  SAKURA[c % SAKURA.length], c % 4 == 0 ? MAT_GILT : MAT_LIT, 0.78, 1.08);
        }
    }

    /** Bamboo garden lantern stand (warm human-scale temple courtyard detail). */
    private void bambooStand(double x, double z, double y) {
        shaftMat(x - 0.35, z, y, y + 3.1, 0.10, 0.08, 6, BAMBOO, MAT_LIT, 0.76, 1.0);
        shaftMat(x + 0.35, z, y, y + 3.1, 0.10, 0.08, 6, BAMBOO, MAT_LIT, 0.76, 1.0);
        boxAO(x - 0.55, y + 2.85, z - 0.10, x + 0.55, y + 3.05, z + 0.10, BAMBOO_DARK, MAT_LIT, 0.80, 1.0);
        boxAO(x - 0.45, y + 0.75, z - 0.08, x + 0.45, y + 0.92, z + 0.08, BAMBOO, MAT_LIT, 0.80, 1.0);
        hangingLantern(x, z, y + 2.88, 0.42);
    }

    /** Vertical temple spiritual banner (灵幡) hung near shrine approach. */
    private void sacredBanner(double x, double z, double topY, double h, int bodyCol) {
        boxMat(x - 0.65, topY, z - 0.08, x + 0.65, topY + 0.16, z + 0.08, GOLD, MAT_GILT);
        boxAO(x - 0.50, topY - h, z - 0.05, x + 0.50, topY, z + 0.05, bodyCol, MAT_LIT, 0.84, 1.0);
        boxMat(x - 0.14, topY - h * 0.82, z - 0.07, x + 0.14, topY - h * 0.14, z + 0.07, GOLD_BRIGHT, MAT_GILT);
        // Three fluttering bottom tails.
        for (int t = -1; t <= 1; t++) {
            boxAO(x + t * 0.30 - 0.09, topY - h - 0.85, z - 0.04, x + t * 0.30 + 0.09, topY - h, z + 0.04,
                  t == 0 ? GOLD : SHIDE, t == 0 ? MAT_GILT : MAT_LIT, 0.85, 1.0);
        }
    }

    /** Weathered floating ruined torii ascending into the mid-high mist toward the sky clock. */
    private void ruinedToriiLocal(boolean brokenRight) {
        for (int side : new int[]{-1, 1}) {
            double px = side * 12.0;
            double topH = (brokenRight && side > 0) ? 16.5 : 22.8;
            shaftMat(px, 0, 2.5, topH, 1.32, 1.14, 8, LACQUER_DARK, MAT_LIT, 0.70, 0.98);
            shaftMat(px, 0, 1.0, 2.8, 1.55, 1.38, 8, STONE_DARK, MAT_LIT, 0.66, 0.92);
        }
        // Fractured lower tie-beam (nuki) missing one outer tip.
        boxAO(-15.5, 16.2, -0.9, brokenRight ? 9.5 : 15.5, 17.8, 0.9, LACQUER, MAT_LIT, 0.74, 0.98);
        // Sweeping top lintel broken cleanly on one side for poetic ancient ruin feel.
        int endI = brokenRight ? 4 : 10;
        for (int i = -10; i < endI; i++) {
            double x = i * 1.9, X = x + 1.9;
            double y = 22.0 + 3.2 * Math.pow(x / 21.0, 4), Y = 22.0 + 3.2 * Math.pow(X / 21.0, 4);
            beam(x, y, X, Y, -1.3, 2.6, 1.2, LACQUER, MAT_LIT);
            beam(x, y + 1.2, X, Y + 1.2, -1.65, 3.3, 0.25, GOLD, MAT_GILT);
            beam(x, y + 1.45, X, Y + 1.45, -1.85, 3.7, 0.82, INK, MAT_LIT);
        }
    }

    private void angledBeam(double x0, double y0, double z0, double x1, double y1, double z1, double r, int color) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4) return;
        double px = -dz, py = 0, pz = dx;
        double plen = Math.hypot(px, pz);
        if (plen < 1e-4) { px = 1; pz = 0; } else { px /= plen; pz /= plen; }
        double qx = dy * pz - dz * py;
        double qy = dz * px - dx * pz;
        double qz = dx * py - dy * px;
        double qlen = Math.sqrt(qx * qx + qy * qy + qz * qz);
        qx /= qlen; qy /= qlen; qz /= qlen;
        double[][] offs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int i = 0; i < 4; i++) {
            double[] a = offs[i], c = offs[(i + 1) % 4];
            double ax = (px * a[0] + qx * a[1]) * r, ay = (py * a[0] + qy * a[1]) * r, az = (pz * a[0] + qz * a[1]) * r;
            double cx = (px * c[0] + qx * c[1]) * r, cy = (py * c[0] + qy * c[1]) * r, cz = (pz * c[0] + qz * c[1]) * r;
            quad(x0 + ax, y0 + ay, z0 + az, x0 + cx, y0 + cy, z0 + cz,
                 x1 + cx, y1 + cy, z1 + cz, x1 + ax, y1 + ay, z1 + az, color, MAT_LIT);
        }
    }

    // ---------- BRIDGE MODULES (Deck top at y = 0.50 matching DARK_OAK_SLAB, water at y = -0.04) ----------

    /** Entrance threshold (z = -1.5 .. 0.4): stone step, heavy corner posts with giboshi, stone lanterns. */
    static void bridgeEntrance(ShrineMesh m) {
        m.boxAO(-5.4, -0.06, -1.6, 5.4, 0.24, -0.5, STONE_DARK, MAT_LIT, 0.72, 0.94);
        m.boxAO(-5.2, 0.24, -0.6, 5.2, 0.48, 0.15, STONE_LIGHT, MAT_LIT, 0.80, 1.0);
        for (int side : new int[]{-1, 1}) {
            double x = side * 4.82;
            m.shaftMat(x, -0.1, -2.6, 0.4, 0.62, 0.54, 8, MOSS_STONE, MAT_LIT, 0.65, 0.90);
            m.boxAO(x - 0.34, 0.36, -0.44, x + 0.34, 2.05, 0.24, LACQUER, MAT_LIT, 0.72, 1.0);
            m.boxMat(x - 0.38, 1.88, -0.48, x + 0.38, 2.08, 0.28, GOLD, MAT_GILT);
            m.giboshi(x, -0.1, 2.08, 1.15);
            // Flanking stone Toro lanterns on small water pedestals at bridge entrance.
            double lx = side * 7.2, lz = -0.6;
            m.shaftMat(lx, lz, -2.4, 0.12, 1.25, 0.98, 8, STONE_DARK, MAT_LIT, 0.68, 0.92);
            m.stoneLantern(lx, lz, 0.12, 0.92);
        }
    }

    /** Main 8-block bridge span. accent=true adds submerged stone piers + hanging paper lanterns. */
    static void bridgeSpan(ShrineMesh m, boolean accent) {
        // Under-deck longitudinal stringers & transverse beams (visible above/in water).
        for (double sx : new double[]{-4.2, -1.5, 1.5, 4.2}) {
            m.boxAO(sx - 0.16, 0.14, 0, sx + 0.16, 0.36, 8, WOOD, MAT_LIT, 0.66, 0.90);
        }
        for (double bz : new double[]{0.5, 4.0, 7.5}) {
            m.boxAO(-5.12, 0.10, bz - 0.18, 5.12, 0.36, bz + 0.18, WOOD, MAT_LIT, 0.64, 0.88);
        }
        // Planked timber deck (top = 0.50 exact collision match) with subtle per-plank color variation.
        for (int i = 0; i < 12; i++) {
            double z = i * (8.0 / 12.0);
            double var = 0.94 + hash(i * 17 + (accent ? 97 : 13)) * 0.12;
            int plankCol = scaleColor(i % 2 == 0 ? 0x8f564c : 0x9b6052, var);
            m.boxAO(-4.68, 0.36, z + 0.014, 4.68, 0.50, z + (8.0 / 12.0) - 0.014, plankCol, MAT_LIT, 0.82, 1.0);
        }
        // Side fascia / kōran ear-boards + gold metal bracket plates.
        for (int side : new int[]{-1, 1}) {
            double x = side * 4.82;
            m.boxAO(x - 0.24, 0.24, 0, x + 0.24, 0.56, 8, LACQUER_DARK, MAT_LIT, 0.72, 0.98);
            m.boxMat(x - 0.27, 0.44, 0, x + 0.27, 0.52, 8, GOLD, MAT_GILT);
            // 3-tier vermilion railings (lower, mid, top curved cap + gold trim).
            m.boxAO(x - 0.11, 0.72, 0, x + 0.11, 0.88, 8, LACQUER_DARK, MAT_LIT, 0.78, 0.98);
            m.boxAO(x - 0.11, 1.15, 0, x + 0.11, 1.30, 8, LACQUER, MAT_LIT, 0.82, 1.0);
            m.boxAO(x - 0.15, 1.56, 0, x + 0.15, 1.72, 8, LACQUER, MAT_LIT, 0.84, 1.0);
            m.boxMat(x - 0.17, 1.72, 0, x + 0.17, 1.79, 8, GOLD, MAT_GILT);
            // Balusters every 2 blocks.
            for (double bz : new double[]{2.0, 6.0}) {
                m.boxAO(x - 0.075, 0.56, bz - 0.075, x + 0.075, 1.58, bz + 0.075, LACQUER, MAT_LIT, 0.76, 1.0);
            }
            // Mid-span newel post at z = 4.0 with golden giboshi finial.
            m.boxAO(x - 0.20, 0.50, 3.80, x + 0.20, 1.94, 4.20, LACQUER, MAT_LIT, 0.75, 1.0);
            m.boxMat(x - 0.23, 1.82, 3.77, x + 0.23, 1.95, 4.23, GOLD, MAT_GILT);
            m.giboshi(x, 4.0, 1.95, 0.82);

            if (accent) {
                // Heavy submerged pier + stone footing + luminous waterline collar at z = 0.5.
                m.shaftMat(x, 0.5, -2.8, -0.15, 0.68, 0.56, 8, MOSS_STONE, MAT_LIT, 0.62, 0.88);
                m.shaftMat(x, 0.5, -0.20, 0.36, 0.44, 0.40, 8, LACQUER_DARK, MAT_LIT, 0.70, 0.95);
                // Tall lantern post + bracket arm + glowing hanging paper lantern over the water!
                m.boxAO(x - 0.25, 0.48, 0.25, x + 0.25, 3.45, 0.75, LACQUER, MAT_LIT, 0.74, 1.0);
                m.boxAO(x - 0.28, 3.35, 0.22, x + 0.28, 3.55, 0.78, INK, MAT_LIT, 0.82, 1.0);
                m.giboshi(x, 0.5, 3.55, 0.88);
                // Cantilever arm extending outward over the water.
                double armOut = x + side * 1.15;
                m.boxAO(Math.min(x, armOut), 3.12, 0.40, Math.max(x, armOut), 3.30, 0.60, LACQUER, MAT_LIT, 0.82, 1.0);
                m.boxMat(Math.min(x, armOut), 3.28, 0.38, Math.max(x, armOut), 3.34, 0.62, GOLD, MAT_GILT);
                m.hangingLantern(armOut, 0.5, 3.14, 0.50);
                // Clustered glowing Omamori / Ema charm curtains hanging gracefully beneath the bridge railing!
                for (int om = 0; om < 5; om++) {
                    double oz = 1.3 + om * 1.35;
                    double ox = x + side * 0.24;
                    double len = 0.42 + (om % 2) * 0.14;
                    m.boxMat(ox - 0.05, 1.56 - len, oz - 0.14, ox + 0.05, 1.56, oz + 0.14, OMAMORI[om % OMAMORI.length], MAT_GLOW);
                    m.boxMat(ox - 0.06, 1.50, oz - 0.16, ox + 0.06, 1.57, oz + 0.16, GOLD, MAT_GILT);
                }
                // Festival braided shimenawa rope sagging lightly along the outer rail.
                for (int rIdx = 0; rIdx < 6; rIdx++) {
                    double t0 = rIdx / 6.0, t1 = (rIdx + 1) / 6.0;
                    double z0 = 0.8 + t0 * 6.8, z1 = 0.8 + t1 * 6.8;
                    double y0 = 1.44 - 0.34 * 4 * t0 * (1 - t0), y1 = 1.44 - 0.34 * 4 * t1 * (1 - t1);
                    m.angledBeam(x + side * 0.22, y0, z0, x + side * 0.22, y1, z1, 0.075, ROPE);
                }
            } else {
                // Standard pier post at z = 0.5 with giboshi.
                m.shaftMat(x, 0.5, -1.8, 0.36, 0.34, 0.30, 8, WOOD, MAT_LIT, 0.65, 0.90);
                m.boxAO(x - 0.23, 0.50, 0.27, x + 0.23, 2.02, 0.73, LACQUER, MAT_LIT, 0.74, 1.0);
                m.boxMat(x - 0.26, 1.90, 0.24, x + 0.26, 2.03, 0.76, GOLD, MAT_GILT);
                m.giboshi(x, 0.5, 2.03, 0.95);
            }
        }
    }

    /** Shrine wharf / bridge end landing (z = 79.6 .. 82.5). */
    static void bridgeWharf(ShrineMesh m) {
        m.boxAO(-6.2, -0.06, 79.8, 6.2, 0.46, 82.8, STONE, MAT_LIT, 0.74, 0.98);
        m.boxAO(-6.5, 0.42, 79.6, 6.5, 0.52, 83.0, STONE_LIGHT, MAT_LIT, 0.84, 1.0);
        for (int side : new int[]{-1, 1}) {
            m.stoneLantern(side * 6.0, 81.2, 0.52, 0.95);
        }
    }

    // ---------- GRAND SHINTO SHRINE (Centered at z = SHRINE_CENTER = 104, roof peak y ≈ 38.8) ----------

    private void beam(double x, double y, double X, double Y, double z, double depth, double h, int color, int mat) {
        quad(x, y, z, X, Y, z, X, Y + h, z, x, y + h, z, color, mat);
        quad(X, Y, z + depth, x, y, z + depth, x, y + h, z + depth, X, Y + h, z + depth, color, mat);
        quad(x, y + h, z + depth, X, Y + h, z + depth, X, Y + h, z, x, y + h, z, color, mat);
        quad(x, y, z, X, Y, z, X, Y, z + depth, x, y, z + depth, scaleColor(color, 0.62), mat);
        quad(x, y, z + depth, x, y, z, x, y + h, z, x, y + h, z + depth, color, mat);
        quad(X, Y, z, X, Y, z + depth, X, Y + h, z + depth, X, Y + h, z, color, mat);
    }

    /** Grand vermilion pillar with stone base, black kishobashira collar, gold band, and tiered tokyo brackets. */
    private void shrinePillar(double x, double z, double y, double top, double r, boolean withBrackets) {
        boxAO(x - r * 1.35, y, z - r * 1.35, x + r * 1.35, y + 0.95, z + r * 1.35, STONE_LIGHT, MAT_LIT, 0.72, 0.98);
        shaftMat(x, z, y + 0.95, top, r, r * 0.88, 10, LACQUER, MAT_LIT, 0.74, 1.0);
        shaftMat(x, z, y + 0.95, y + 2.45, r * 1.08, r * 1.08, 10, INK, MAT_LIT, 0.78, 0.96);
        shaftMat(x, z, y + 2.42, y + 2.66, r * 1.12, r * 1.12, 10, GOLD, MAT_GILT, 0.92, 1.0);
        if (withBrackets) {
            // 3-tier stepping Tokyo brackets (斗拱) with gilded accents.
            boxAO(x - r * 1.45, top - 1.55, z - r * 1.45, x + r * 1.45, top - 1.05, z + r * 1.45, WOOD, MAT_LIT, 0.74, 0.94);
            boxAO(x - r * 2.05, top - 1.05, z - r * 1.95, x + r * 2.05, top - 0.50, z + r * 1.95, LACQUER, MAT_LIT, 0.78, 0.98);
            boxMat(x - r * 2.45, top - 0.50, z - r * 2.30, x + r * 2.45, top - 0.12, z + r * 2.30, GOLD, MAT_GILT);
        } else {
            boxAO(x - r * 1.4, top - 1.0, z - r * 1.3, x + r * 1.4, top, z + r * 1.3, WOOD, MAT_LIT, 0.76, 0.96);
        }
    }

    /** Twisted Shimenawa straw rope + dangling white zigzag Shide paper streamers. */
    private void shimenawa(double x0, double x1, double yEnd, double sag, double z, double thick, int shideCount) {
        int segs = 16;
        for (int i = 0; i < segs; i++) {
            double t0 = i / (double) segs, t1 = (i + 1) / (double) segs;
            double xa = x0 + (x1 - x0) * t0, xb = x0 + (x1 - x0) * t1;
            double s0 = 4.0 * t0 * (1.0 - t0), s1 = 4.0 * t1 * (1.0 - t1);
            double ya = yEnd - sag * s0, yb = yEnd - sag * s1;
            double r = thick * (0.45 + 0.55 * s0);
            beam(xa, ya - r * 0.5, xb, yb - r * 0.5, z - r * 0.5, r, r, i % 2 == 0 ? ROPE : scaleColor(ROPE, 0.88), MAT_LIT);
        }
        for (int i = 1; i <= shideCount; i++) {
            double t = i / (double) (shideCount + 1);
            double sx = x0 + (x1 - x0) * t;
            double sy = yEnd - sag * 4.0 * t * (1.0 - t) - thick * 0.35;
            double hs = thick * 1.35;
            // 3-step zigzag paper shide.
            boxMat(sx - hs * 0.25, sy - hs * 0.8, z - 0.08, sx + hs * 0.25, sy, z + 0.08, SHIDE, MAT_LIT);
            boxMat(sx - hs * 0.05, sy - hs * 1.45, z - 0.08, sx + hs * 0.45, sy - hs * 0.75, z + 0.08, SHIDE, MAT_LIT);
            boxMat(sx - hs * 0.30, sy - hs * 2.05, z - 0.08, sx + hs * 0.18, sy - hs * 1.35, z + 0.08, SHIDE, MAT_LIT);
        }
    }

    /** Reusable Myojin Torii gate (used for main shrine entrance and floating sea torii). */
    private void toriiLocal(double z, boolean withShimenawa) {
        for (int side : new int[]{-1, 1}) {
            double px = side * 12.0;
            // Submerged stone footing + black kamebara base + tapered vermilion pillar.
            shaftMat(px, z, -2.5, 0.2, 2.35, 2.05, 10, MOSS_STONE, MAT_LIT, 0.65, 0.90);
            shaftMat(px, z, 0.0, 2.6, 1.95, 1.52, 10, INK, MAT_LIT, 0.72, 0.95);
            shaftMat(px, z, 2.5, 2.85, 1.56, 1.56, 10, GOLD, MAT_GILT, 0.92, 1.0);
            shaftMat(px, z, 2.8, 22.8, 1.38, 1.18, 10, LACQUER, MAT_LIT, 0.76, 1.0);
            // Pillar top daiwa collar ring.
            shaftMat(px, z, 21.8, 22.8, 1.50, 1.50, 10, INK, MAT_LIT, 0.80, 0.96);
        }
        // Penetrating lower tie-beam (nuki) with black wedges.
        boxAO(-16.8, 16.3, z - 0.95, 16.8, 18.0, z + 0.95, LACQUER, MAT_LIT, 0.76, 1.0);
        for (int side : new int[]{-1, 1}) {
            boxAO(side * 12.0 - 1.85, 16.1, z - 1.15, side * 12.0 + 1.85, 18.2, z + 1.15, INK, MAT_LIT, 0.80, 0.96);
        }
        // Central gilded name tablet (gakuzuka).
        boxMat(-1.85, 17.4, z - 1.25, 1.85, 22.6, z + 1.25, GOLD, MAT_GILT);
        boxAO(-1.45, 17.85, z - 1.34, 1.45, 22.15, z + 1.34, INK, MAT_LIT, 0.85, 1.0);
        boxMat(-0.35, 18.5, z - 1.38, 0.35, 21.5, z - 1.33, GOLD_BRIGHT, MAT_GLOW);
        // Sweeping curved kasagi + shimaki top lintels with gold trim and upturned wing tips.
        for (int i = -11; i < 11; i++) {
            double x = i * 1.9, X = x + 1.9;
            double y = 22.1 + 3.4 * Math.pow(x / 21.0, 4), Y = 22.1 + 3.4 * Math.pow(X / 21.0, 4);
            beam(x, y, X, Y, z - 1.35, 2.7, 1.25, LACQUER, MAT_LIT);
            beam(x, y + 1.25, X, Y + 1.25, z - 1.72, 3.44, 0.28, GOLD, MAT_GILT);
            beam(x, y + 1.53, X, Y + 1.53, z - 1.92, 3.84, 0.88, INK, MAT_LIT);
        }
        if (withShimenawa) {
            shimenawa(-11.2, 11.2, 15.8, 2.4, z - 0.75, 0.82, 5);
        }
    }

    /**
     * Thick multi-layered curved irimoya roof: top ribbed tiles, gold-trimmed fascia, wooden soffit,
     * exposed rafters underneath, heavy ridge beam, optional chigi & katsuogi & gegyo ornaments.
     */
    private void roof(double width, double depth, double ridge, double base, double height, boolean grandCrest) {
        double thick = 0.85;
        for (int flank = 0; flank < 4; flank++) {
            int n = flank % 2 == 0 ? 32 : 16;
            for (int i = 0; i < n; i++) {
                double u = 2.0 * i / n - 1.0, U = 2.0 * (i + 1) / n - 1.0;
                for (int row = 0; row < 8; row++) {
                    double v = row / 8.0, V = (row + 1) / 8.0;
                    int c = i % 4 == 0 ? TILE_LIGHT : (row == 0 ? TILE_DARK : TILE);
                    // Top tile surface.
                    roofQuad(width, depth, ridge, base, height, flank, u, U, v, V, c, MAT_LIT, false);
                    // Underside wooden soffit (gives real 3D roof thickness when looking up!).
                    if (row < 5) {
                        roofQuad(width - 0.25, depth - 0.25, ridge, base - thick, height, flank, u, U, v, V,
                                scaleColor(WOOD, 0.72), MAT_LIT, true);
                    }
                }
                // Eaves fascia board + golden trim strip closing the edge between top and soffit.
                roofFascia(width, depth, ridge, base, height, flank, u, U, -0.24, 0.0, GOLD, MAT_GILT);
                roofFascia(width, depth, ridge, base, height, flank, u, U, -thick, -0.24, WOOD, MAT_LIT);

                // Exposed rafters (垂木 / taruki) protruding neatly under the eaves!
                if (i % 2 == 0) {
                    double um = (u + U) * 0.5;
                    double du = 0.018;
                    roofRafter(width, depth, ridge, base - thick - 0.14, height, flank, um - du, um + du);
                }
            }
        }
        // Main ridge beam (大棟) with dark tile body + gold crest bar + onigawara end caps.
        double topY = base + height;
        boxAO(-ridge - 0.9, topY - 0.20, -0.82, ridge + 0.9, topY + 0.78, 0.82, INK, MAT_LIT, 0.78, 1.0);
        boxMat(-ridge - 1.0, topY + 0.78, -0.45, ridge + 1.0, topY + 1.02, 0.45, GOLD, MAT_GILT);
        for (int sign : new int[]{-1, 1}) {
            double rx = sign * (ridge + 0.7);
            // Onigawara ridge end ornament.
            boxAO(rx - 0.45, topY - 0.1, -1.05, rx + 0.45, topY + 1.45, 1.05, INK, MAT_LIT, 0.80, 1.0);
            boxMat(rx - 0.50, topY + 1.25, -0.75, rx + 0.50, topY + 1.65, 0.75, GOLD, MAT_GILT);
            // Gable Gegyo (懸魚) golden pendant beneath ridge ends.
            boxMat(rx - 0.22, topY - 2.3, -0.55, rx + 0.22, topY - 0.2, 0.55, GOLD, MAT_GILT);
        }
        if (grandCrest) {
            // Iconic Shinto crossed Chigi (千木) soaring from both ends of the upper ridge!
            for (int sign : new int[]{-1, 1}) {
                double cx = sign * (ridge - 1.2);
                angledBeam(cx, topY - 0.6, -1.6, cx + sign * 1.4, topY + 4.4, 2.3, 0.34, GOLD);
                angledBeam(cx, topY - 0.6, 1.6, cx + sign * 1.4, topY + 4.4, -2.3, 0.34, GOLD);
            }
            // 5 horizontal Katsuogi (堅魚木) sacred ridge logs with gold collar bands!
            for (int k = -2; k <= 2; k++) {
                double kx = k * (ridge * 0.34);
                boxAO(kx - 0.48, topY + 0.98, -1.65, kx + 0.48, topY + 1.72, 1.65, WOOD_LIGHT, MAT_LIT, 0.82, 1.0);
                boxMat(kx - 0.52, topY + 0.94, -1.72, kx + 0.52, topY + 1.76, -1.32, GOLD, MAT_GILT);
                boxMat(kx - 0.52, topY + 0.94, 1.32, kx + 0.52, topY + 1.76, 1.72, GOLD, MAT_GILT);
            }
        } else {
            for (int sign : new int[]{-1, 1}) {
                double x = sign * ridge;
                beam(x, topY + 0.35, x + sign * 2.6, topY + 2.5, -0.35, 0.70, 0.42, GOLD, MAT_GILT);
            }
        }
    }

    private double[] roofPos(double w, double d, double ridge, double base, double h, int side, double u, double v) {
        double width = w + (ridge - w) * v;
        double depth = d * (1.0 - v);
        double x = side % 2 == 0 ? u * width : (side == 1 ? width : -width);
        double z = side % 2 == 1 ? u * depth : (side == 0 ? -depth : depth);
        double y = base + h * (0.32 * v + 0.68 * v * v) + 2.8 * Math.pow(Math.abs(u), 4.5) * (1.0 - v) * (1.0 - v);
        return new double[]{x, y, z};
    }

    private void roofQuad(double w, double d, double ridge, double base, double h, int side,
                          double u, double U, double v, double V, int c, int mat, boolean flip) {
        double[] p0 = roofPos(w, d, ridge, base, h, side, u, v);
        double[] p1 = roofPos(w, d, ridge, base, h, side, U, v);
        double[] p2 = roofPos(w, d, ridge, base, h, side, U, V);
        double[] p3 = roofPos(w, d, ridge, base, h, side, u, V);
        if (flip) {
            quad(p0[0], p0[1], p0[2], p3[0], p3[1], p3[2], p2[0], p2[1], p2[2], p1[0], p1[1], p1[2], c, mat);
        } else {
            quad(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], c, mat);
        }
    }

    private void roofFascia(double w, double d, double ridge, double base, double h, int side,
                            double u, double U, double yBot, double yTop, int c, int mat) {
        double[] b0 = roofPos(w, d, ridge, base + yBot, h, side, u, 0);
        double[] b1 = roofPos(w, d, ridge, base + yBot, h, side, U, 0);
        double[] t1 = roofPos(w, d, ridge, base + yTop, h, side, U, 0);
        double[] t0 = roofPos(w, d, ridge, base + yTop, h, side, u, 0);
        quad(b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], t1[0], t1[1], t1[2], t0[0], t0[1], t0[2], c, mat);
    }

    private void roofRafter(double w, double d, double ridge, double base, double h, int side, double u, double U) {
        double[] p0 = roofPos(w - 0.1, d - 0.1, ridge, base, h, side, u, 0.0);
        double[] p1 = roofPos(w - 0.1, d - 0.1, ridge, base, h, side, U, 0.0);
        double[] p2 = roofPos(w - 0.1, d - 0.1, ridge, base, h, side, U, 0.42);
        double[] p3 = roofPos(w - 0.1, d - 0.1, ridge, base, h, side, u, 0.42);
        quad(p0[0], p0[1], p0[2], p3[0], p3[1], p3[2], p2[0], p2[1], p2[2], p1[0], p1[1], p1[2], WOOD_LIGHT, MAT_LIT);
    }

    /** Stylized Komainu guardian lion-dog statue on a stone pedestal. */
    private void komainu(double x, double z, double y, int faceSign) {
        boxAO(x - 1.05, y, z - 1.15, x + 1.05, y + 1.55, z + 1.15, STONE_DARK, MAT_LIT, 0.72, 0.96);
        boxAO(x - 1.18, y + 1.55, z - 1.28, x + 1.18, y + 1.82, z + 1.28, STONE_LIGHT, MAT_LIT, 0.84, 1.0);
        double by = y + 1.82;
        // Seated body, chest, mane, head, and upright tail.
        boxAO(x - 0.52, by, z - 0.55, x + 0.52, by + 1.15, z + 0.65, STONE_LIGHT, MAT_LIT, 0.78, 1.0);
        boxAO(x - 0.62, by + 0.85, z - 0.72, x + 0.62, by + 1.75, z + 0.20, STONE, MAT_LIT, 0.82, 1.0);
        boxAO(x - 0.46, by + 1.45, z - 0.85, x + 0.46, by + 2.18, z - 0.02, STONE_LIGHT, MAT_LIT, 0.88, 1.0);
        boxMat(x - 0.24, by + 1.82, z - 0.88, x - 0.12, by + 1.94, z - 0.83, GOLD_BRIGHT, MAT_GLOW);
        boxMat(x + 0.12, by + 1.82, z - 0.88, x + 0.24, by + 1.94, z - 0.83, GOLD_BRIGHT, MAT_GLOW);
        boxAO(x - 0.22, by + 0.50, z + 0.55, x + 0.22, by + 1.65, z + 0.92, STONE, MAT_LIT, 0.80, 1.0);
        // Subtle inward turn accent.
        boxAO(x + faceSign * 0.20 - 0.15, by + 2.15, z - 0.45, x + faceSign * 0.20 + 0.15, by + 2.45, z - 0.15, STONE_LIGHT, MAT_LIT, 0.88, 1.0);
    }

    static void shrine(ShrineMesh m) {
        // 1. Irregular rocky island base descending below the mirror lake (y = -2.6..4.4).
        m.boxAO(-27, -2.6, -16.5, 27, 0.2, 22, MOSS_STONE, MAT_LIT, 0.60, 0.86);
        m.boxAO(-25.5, 0.0, -15.0, 25.5, 3.6, 20.5, STONE_DARK, MAT_LIT, 0.68, 0.94);
        m.boxAO(-26.0, 3.6, -15.5, 26.0, 4.4, 21.0, STONE_LIGHT, MAT_LIT, 0.82, 1.0);
        // Natural coastal boulders encircling the shrine island shoreline.
        for (int i = 0; i < 26; i++) {
            double ang = i * 2.0 * Math.PI / 26.0;
            if (Math.abs(ang + Math.PI * 0.5) < 0.35 || Math.abs(ang - Math.PI * 1.5) < 0.35) continue;
            double rx = 27.5 + hash(i * 19 + 3) * 4.5;
            double rz = 20.5 + hash(i * 19 + 5) * 4.0;
            double bx = Math.cos(ang) * rx;
            double bz = 2.5 + Math.sin(ang) * rz;
            double bw = 2.0 + hash(i * 19 + 7) * 2.4;
            double bh = 1.0 + hash(i * 19 + 11) * 2.2;
            m.boxAO(bx - bw, -2.2, bz - bw, bx + bw, bh, bz + bw, i % 3 == 0 ? MOSS_STONE : STONE_DARK, MAT_LIT, 0.62, 0.94);
        }

        // 2. Grand Myojin Torii standing at the island approach (z = -28).
        m.toriiLocal(-28.0, true);

        // 3. Wide 10-step stone stairway + cheek walls + Stone Toro lanterns + Komainu statues.
        for (int step = 0; step < 10; step++) {
            m.boxAO(-8.8, -0.2, -23.5 + step, 8.8, 0.44 * (step + 1), -22.48 + step,
                    step % 2 == 0 ? STONE : STONE_LIGHT, MAT_LIT, 0.78, 1.0);
        }
        for (int side : new int[]{-1, 1}) {
            m.boxAO(side * 9.3 - 0.75, -0.4, -23.6, side * 9.3 + 0.75, 4.8, -14.0, STONE_DARK, MAT_LIT, 0.70, 0.96);
            m.boxAO(side * 9.3 - 0.85, 4.8, -23.8, side * 9.3 + 0.85, 5.15, -13.8, STONE_LIGHT, MAT_LIT, 0.84, 1.0);
            m.stoneLantern(side * 12.2, -20.5, 0.0, 1.05);
            m.komainu(side * 10.6, -15.4, 4.4, -side);
        }

        // 4. Haiden (Front Worship Hall) + protruding Kohai (Entrance Portico).
        m.boxAO(-20, 4.4, -8.5, 20, 17.5, 9.5, WOOD, MAT_LIT, 0.72, 0.96);
        // Warm glowing shoji lattice panels along front facade.
        for (int x = -16; x <= 16; x += 8) {
            if (x == 0) continue;
            m.boxMat(x - 2.6, 6.2, -8.62, x + 2.6, 15.0, -8.50, IVORY, MAT_GLOW);
            for (int j = -2; j <= 2; j++) {
                m.boxAO(x + j - 0.09, 6.2, -8.74, x + j + 0.09, 15.0, -8.58, WOOD, MAT_LIT, 0.82, 1.0);
            }
            for (int j = 8; j <= 14; j += 2) {
                m.boxAO(x - 2.6, j, -8.75, x + 2.6, j + 0.14, -8.58, WOOD, MAT_LIT, 0.82, 1.0);
            }
        }
        // Central sacred doorway, offering box (saisenbako), thick bell rope (suzuo) & golden bell!
        m.boxAO(-3.2, 4.4, -8.85, 3.2, 13.8, -8.52, LACQUER, MAT_LIT, 0.75, 1.0);
        m.boxMat(-2.7, 5.0, -8.92, 2.7, 13.3, -8.80, LANTERN_GLOW, MAT_GLOW);
        m.boxAO(-0.14, 4.4, -8.98, 0.14, 13.8, -8.75, WOOD, MAT_LIT, 0.80, 1.0);
        // Offering box in front of doorway + warm prayer cushions (蒲团) for human-scale temple warmth!
        m.boxAO(-2.6, 4.4, -11.4, 2.6, 6.2, -9.6, WOOD_LIGHT, MAT_LIT, 0.76, 0.98);
        for (double bx = -2.2; bx <= 2.2; bx += 0.55) {
            m.boxAO(bx - 0.07, 6.2, -11.3, bx + 0.07, 6.38, -9.7, WOOD, MAT_LIT, 0.85, 1.0);
        }
        for (double cx : new double[]{-1.4, 1.4}) {
            m.boxAO(cx - 0.78, 4.4, -13.1, cx + 0.78, 4.66, -11.9, CUSHION, MAT_LIT, 0.80, 1.0);
            m.boxMat(cx - 0.82, 4.50, -13.14, cx + 0.82, 4.58, -11.86, GOLD, MAT_GILT);
        }
        // Warm bamboo lantern stands & vertical sacred banners flanking the courtyard!
        for (int side : new int[]{-1, 1}) {
            m.bambooStand(side * 6.4, -15.8, 4.4);
            m.bambooStand(side * 14.5, -14.2, 4.4);
            m.sacredBanner(side * 5.2, -14.5, 16.4, 4.8, LACQUER);
            // Warm bamboo garden fence rail along front terrace edge.
            for (int bx = 11; bx <= 23; bx += 2) {
                m.shaftMat(side * bx, -15.2, 4.4, 6.1, 0.09, 0.08, 6, BAMBOO, MAT_LIT, 0.78, 1.0);
            }
            m.boxAO(side < 0 ? -23.5 : 10.5, 5.25, -15.3, side < 0 ? -10.5 : 23.5, 5.42, -15.1, BAMBOO_DARK, MAT_LIT, 0.82, 1.0);
            m.boxAO(side < 0 ? -23.5 : 10.5, 5.85, -15.3, side < 0 ? -10.5 : 23.5, 6.02, -15.1, BAMBOO, MAT_LIT, 0.84, 1.0);
        }
        // Bell & braided bell rope + front shimenawa under portico eaves.
        m.shaftMat(0, -10.5, 13.8, 15.0, 0.62, 0.42, 8, GOLD_BRIGHT, MAT_GILT, 0.92, 1.0);
        m.shaftMat(0, -10.5, 6.4, 13.8, 0.28, 0.24, 8, IVORY, MAT_LIT, 0.86, 1.0);
        m.shimenawa(-6.2, 6.2, 15.8, 1.4, -11.6, 0.68, 5);

        // Front Kohai portico pillars + main verandah colonnade with Tokyo brackets.
        for (int side : new int[]{-1, 1}) {
            m.shrinePillar(side * 6.8, -14.2, 4.4, 17.8, 0.68, true);
        }
        m.boxAO(-8.4, 17.6, -15.0, 8.4, 18.6, -13.4, LACQUER, MAT_LIT, 0.80, 1.0);
        // Protruding Karahafu-style arched portico roof over entrance steps!
        for (int i = -6; i < 6; i++) {
            double x = i * 1.45, X = x + 1.45;
            double curve = 2.4 * Math.cos(Math.min(Math.PI * 0.5, Math.abs(x) / 9.2 * Math.PI * 0.5));
            double Curve = 2.4 * Math.cos(Math.min(Math.PI * 0.5, Math.abs(X) / 9.2 * Math.PI * 0.5));
            m.beam(x, 18.2 + curve, X, 18.2 + Curve, -16.8, 5.2, 0.68, TILE_LIGHT, MAT_LIT);
            m.beam(x, 18.0 + curve, X, 18.0 + Curve, -17.0, 0.35, 0.26, GOLD, MAT_GILT);
        }

        for (int z : new int[]{-12, 10}) {
            for (int x = -21; x <= 21; x += 7) {
                m.shrinePillar(x, z, 4.4, 18.4, 0.64, true);
            }
            m.boxAO(-23.5, 17.9, z - 0.78, 23.5, 18.9, z + 0.78, LACQUER, MAT_LIT, 0.78, 1.0);
        }
        // Verandah vermilion railings + hanging lanterns.
        for (int side : new int[]{-1, 1}) {
            for (int x = 10; x <= 24; x += 2) {
                m.boxAO(side * x - 0.16, 4.4, -14.8, side * x + 0.16, 6.75, -14.4, LACQUER, MAT_LIT, 0.76, 1.0);
            }
            m.boxAO(side < 0 ? -24.5 : 9.8, 6.55, -14.95, side < 0 ? -9.8 : 24.5, 6.90, -14.25, LACQUER, MAT_LIT, 0.82, 1.0);
            m.boxMat(side < 0 ? -24.5 : 9.8, 6.90, -14.95, side < 0 ? -9.8 : 24.5, 7.00, -14.25, GOLD, MAT_GILT);
            m.giboshi(side * 10.0, -14.6, 7.0, 0.9);
            m.giboshi(side * 24.2, -14.6, 7.0, 0.9);
            for (int z = -14; z <= 18; z += 3) {
                m.boxAO(side * 24.2 - 0.16, 4.4, z - 0.16, side * 24.2 + 0.16, 6.75, z + 0.16, LACQUER, MAT_LIT, 0.76, 1.0);
            }
            m.boxAO(side * 24.2 - 0.34, 6.55, -14.9, side * 24.2 + 0.34, 6.90, 18.6, LACQUER, MAT_LIT, 0.82, 1.0);
            m.hangingLantern(side * 10.5, -12.8, 17.8, 1.0);
            m.hangingLantern(side * 18.2, -12.8, 17.8, 1.0);
            // Side Tamagaki sacred wall wings giving wider shrine courtyard framing.
            m.boxAO(side * 25.2 - 0.45, 4.4, -10, side * 25.2 + 0.45, 8.2, 17, IVORY, MAT_LIT, 0.76, 0.98);
            m.boxAO(side * 25.2 - 0.75, 8.2, -10.4, side * 25.2 + 0.75, 9.1, 17.4, TILE, MAT_LIT, 0.78, 1.0);
        }

        // 5. Lower Haiden thick steepened curved irimoya roof (base 18.6, height 8.6 for grand towering silhouette).
        m.roof(30.2, 18.6, 14.5, 18.6, 8.6, false);

        // 6. Elevated Honden (Inner Sanctuary) rising cleanly behind/above the lower roof.
        m.boxAO(-13.8, 25.0, -4.6, 13.8, 28.4, 7.6, LACQUER, MAT_LIT, 0.76, 1.0);
        for (int x = -10; x <= 10; x += 5) {
            m.boxMat(x - 1.4, 25.8, -4.72, x + 1.4, 27.9, -4.58, LANTERN_GLOW, MAT_GLOW);
            m.boxAO(x - 1.5, 25.7, -4.80, x + 1.5, 25.9, -4.55, WOOD, MAT_LIT, 0.85, 1.0);
        }
        // Steeper monumental upper Honden roof echoing Gothic verticality while staying true to Shinto gold & indigo (peak ≈ 38.8!).
        m.roof(19.6, 9.6, 8.2, 28.4, 9.8, true);

        // 7. Two colossal 42-46 block tall luminous Wish Sakura Trees bridging ground shrine -> high sky clock,
        //    plus two framing rear garden sakura trees!
        m.wishSakuraTree(-25.5, 2.5, 4.2, 1.0, 101);
        m.wishSakuraTree( 25.5, 2.5, 4.2, -1.0, 202);
        m.sakuraTree(-22.0, 16.5, 4.4, 1.55, 303);
        m.sakuraTree( 22.0, 16.5, 4.4, 1.55, 404);
    }

    // ---------- LAYERED SCENE DRESSING (Islets, Floating Sea Torii, 12 Boundary Pillars, Lotus Pads) ----------

    /** Midground & far-boundary architectural anchors baked into one static lit VBO. */
    static void sceneProps(ShrineMesh m) {
        // 1. Two symmetrical Floating Sea Torii (Itsukushima-style) standing in the lake flanking the bridge.
        m.transform(-46, 0, 44, Math.toRadians(38), 0.68);
        m.toriiLocal(0, true);
        m.transform(46, 0, 44, Math.toRadians(-38), 0.68);
        m.toriiLocal(0, true);
        // 1b. Four ascending weathered Floating Ruined Torii leading the eye diagonally up into the sky clock!
        double[][] skyTorii = {
                {-58, 24,  76,  32, 0.56, 1},
                {-40, 48,  94,  22, 0.46, 0},
                { 54, 34,  82, -28, 0.52, 0},
                { 34, 68, 102, -16, 0.40, 1},
        };
        for (double[] st : skyTorii) {
            m.transform(st[0], st[1], st[2], Math.toRadians(st[3]), st[4]);
            m.ruinedToriiLocal(st[5] > 0.5);
        }
        m.resetTransform();

        // 2. Six natural rocky islets with sculpted sakura trees & stone lanterns for rich midground depth.
        double[][] islets = {
                {-52, 16, 1.05, 501, 1},
                { 54, 20, 1.12, 502, 1},
                {-68, 70, 1.25, 503, 1},
                { 66, 72, 1.18, 504, 1},
                {-36, -40, 0.95, 505, 0},
                { 40, -34, 1.02, 506, 0}
        };
        for (double[] isl : islets) {
            double ix = isl[0], iz = isl[1], sc = isl[2];
            int seed = (int) isl[3];
            boolean withLantern = isl[4] > 0.5;
            // Stepped mossy/stone islet base descending beneath the mirror lake.
            m.shaftMat(ix, iz, -2.4, 0.35, 7.2 * sc, 5.4 * sc, 9, MOSS_STONE, MAT_LIT, 0.62, 0.88);
            m.shaftMat(ix + 0.6 * sc, iz - 0.5 * sc, 0.25, 1.65 * sc, 5.0 * sc, 3.6 * sc, 8, STONE_DARK, MAT_LIT, 0.72, 0.96);
            m.shaftMat(ix - 1.2 * sc, iz + 0.8 * sc, -1.6, 1.15 * sc, 4.2 * sc, 2.8 * sc, 7, STONE, MAT_LIT, 0.72, 0.95);
            // Boulders around islet shore.
            for (int r = 0; r < 5; r++) {
                double a = r * 1.26 + hash(seed + r) * 0.5;
                double dist = (3.8 + hash(seed + 20 + r) * 2.2) * sc;
                double bw = (1.1 + hash(seed + 40 + r) * 1.1) * sc;
                double bh = (0.5 + hash(seed + 60 + r) * 1.1) * sc;
                m.boxAO(ix + Math.cos(a) * dist - bw, -1.8, iz + Math.sin(a) * dist - bw,
                        ix + Math.cos(a) * dist + bw, bh, iz + Math.sin(a) * dist + bw,
                        r % 2 == 0 ? MOSS_STONE : STONE_DARK, MAT_LIT, 0.64, 0.94);
            }
            m.sakuraTree(ix + 0.4 * sc, iz - 0.4 * sc, 1.55 * sc, 1.25 * sc, seed);
            if (withLantern) {
                double lx = ix + (ix < 0 ? 3.2 : -3.2) * sc;
                double lz = iz - 2.4 * sc;
                m.stoneLantern(lx, lz, 0.35, 0.92 * sc);
            }
        }

        // 3. Twelve sacred boundary stone lantern pillars every 30 degrees framing the aurora wall!
        for (int i = 0; i < 12; i++) {
            double ang = i * (2.0 * Math.PI / 12.0) + Math.toRadians(15.0);
            double px = Math.sin(ang) * 121.0;
            double pz = Math.cos(ang) * 121.0;
            m.transform(px, 0, pz, -ang, 1.0);
            m.shaftMat(0, 0, -2.6, 0.8, 2.9, 2.2, 8, MOSS_STONE, MAT_LIT, 0.62, 0.90);
            m.boxAO(-1.7, 0.8, -1.7, 1.7, 2.2, 1.7, STONE_DARK, MAT_LIT, 0.72, 0.95);
            m.shaftMat(0, 0, 2.2, 12.5, 1.05, 0.86, 8, STONE, MAT_LIT, 0.74, 0.98);
            // Wrapped shimenawa & white shide around each boundary pillar.
            m.shaftMat(0, 0, 8.8, 9.6, 1.14, 1.14, 8, ROPE, MAT_LIT, 0.84, 1.0);
            for (int s = 0; s < 4; s++) {
                double sa = s * Math.PI * 0.5;
                double sx = Math.cos(sa) * 1.15, sz = Math.sin(sa) * 1.15;
                m.boxAO(sx - 0.14, 7.6, sz - 0.14, sx + 0.14, 8.9, sz + 0.14, SHIDE, MAT_LIT, 0.88, 1.0);
            }
            // Tall shrine lantern crown with bright warm glowing core.
            m.boxAO(-1.45, 12.5, -1.45, 1.45, 13.1, 1.45, LACQUER, MAT_LIT, 0.80, 1.0);
            m.boxMat(-0.98, 13.1, -0.98, 0.98, 15.3, 0.98, LANTERN_GLOW, MAT_GLOW);
            for (int sx : new int[]{-1, 1}) {
                for (int sz : new int[]{-1, 1}) {
                    m.boxAO(sx * 0.98 - 0.16, 13.1, sz * 0.98 - 0.16, sx * 0.98 + 0.16, 15.4, sz * 0.98 + 0.16, LACQUER, MAT_LIT, 0.82, 1.0);
                }
            }
            m.shaftMat(0, 0, 15.35, 16.45, 2.35, 0.65, 4, TILE_DARK, MAT_LIT, 0.78, 1.0);
            m.giboshi(0, 0, 16.45, 1.15);
            m.resetTransform();
        }

        // 4. Clustered lotus lily pads & pale pink lotus flowers near the bridge and islets (y = -0.02).
        double[][] lotusPockets = {
                {-10, 10}, {11, 14}, {-13, 30}, {12, 34}, {-11, 52}, {13, 56},
                {-15, 70}, {16, 72}, {-32, 22}, {34, 26}, {-44, 18}, {46, 22},
                {-26, 62}, {28, 60}, {-18, -12}, {20, -10}
        };
        for (int p = 0; p < lotusPockets.length; p++) {
            double cx = lotusPockets[p][0], cz = lotusPockets[p][1];
            for (int k = 0; k < 9; k++) {
                int hk = p * 41 + k * 7 + 700;
                double a = hash(hk + 1) * 2.0 * Math.PI;
                double dist = 0.8 + hash(hk + 2) * 7.8;
                double lx = cx + Math.cos(a) * dist;
                double lz = cz + Math.sin(a) * dist;
                if (Math.abs(lx) < 5.6 && lz > -2 && lz < 84) continue;
                double pr = 0.42 + hash(hk + 3) * 0.48;
                int leafCol = k % 2 == 0 ? 0x2b5f4a : 0x357258;
                // Flat octagonal lily pad just skimming the water surface.
                double py = -0.015;
                for (int s = 0; s < 7; s++) {
                    double a0 = a + s * (2.0 * Math.PI / 8.0);
                    double a1 = a + (s + 1) * (2.0 * Math.PI / 8.0);
                    m.emit(lx, py, lz, leafCol, MAT_LIT, 0, 1, 0);
                    m.emit(lx + Math.cos(a0) * pr, py, lz + Math.sin(a0) * pr, scaleColor(leafCol, 0.86), MAT_LIT, 0, 1, 0);
                    m.emit(lx + Math.cos(a1) * pr, py, lz + Math.sin(a1) * pr, scaleColor(leafCol, 0.86), MAT_LIT, 0, 1, 0);
                    m.emit(lx, py, lz, leafCol, MAT_LIT, 0, 1, 0);
                }
                // Occasional pale pink lotus flower rising from the pad.
                if (k < 2) {
                    double fr = pr * 0.52;
                    for (int petal = 0; petal < 6; petal++) {
                        double pa = a + petal * (Math.PI / 3.0);
                        double ca = Math.cos(pa), sa = Math.sin(pa);
                        double txp = -sa * fr * 0.36, tzp = ca * fr * 0.36;
                        m.quad(lx + txp, py + 0.02, lz + tzp,
                               lx - txp, py + 0.02, lz - tzp,
                               lx + ca * fr - txp * 0.4, py + fr * 0.72, lz + sa * fr - tzp * 0.4,
                               lx + ca * fr + txp * 0.4, py + fr * 0.72, lz + sa * fr + tzp * 0.4,
                               0xfbcce0, MAT_GILT);
                    }
                    m.boxMat(lx - 0.07, py + 0.04, lz - 0.07, lx + 0.07, py + 0.20, lz + 0.07, GOLD_BRIGHT, MAT_GLOW);
                }
            }
        }
    }

    // ---------- UNLIT MESHES (Exterior Shell Sphere, Non-Grid Boundary Stars, High Astrolabe) ----------

    static void sphere(ShrineMesh m) {
        for (int ring = 0; ring < 40; ring++) {
            double a = Math.PI * (ring / 40.0 - 0.5), b = a + Math.PI / 40.0;
            for (int i = 0; i < 96; i++) {
                double u = i * Math.PI / 48.0, v = (i + 1) * Math.PI / 48.0;
                m.quad(Math.cos(a) * Math.cos(u), Math.sin(a), Math.cos(a) * Math.sin(u),
                       Math.cos(b) * Math.cos(u), Math.sin(b), Math.cos(b) * Math.sin(u),
                       Math.cos(b) * Math.cos(v), Math.sin(b), Math.cos(b) * Math.sin(v),
                       Math.cos(a) * Math.cos(v), Math.sin(a), Math.cos(a) * Math.sin(v), 0x030205, 255);
            }
        }
    }

    /** ~620 randomly distributed non-grid boundary star quads (replaces aliased shader star grid). */
    static void boundaryStars(ShrineMesh m) {
        int[] starColors = {0xfff6e0, 0xd8d0ff, 0xffd0e8, 0xb8f4ff};
        for (int i = 0; i < 620; i++) {
            double a = hash(i * 29 + 1) * 2.0 * Math.PI;
            double h = Math.pow(hash(i * 29 + 3), 0.85);
            double r = 123.5 + hash(i * 29 + 5) * 14.5 + Math.max(0, h - 0.76) * 19.0;
            double y = 4.0 + h * 184.0;
            double x = Math.sin(a) * r, z = Math.cos(a) * r;
            double size = (i % 9 == 0 ? 0.62 : 0.34) * (0.75 + hash(i * 29 + 7) * 0.6);
            int col = starColors[i % starColors.length];
            int alpha = (int) ((165 + hash(i * 29 + 11) * 85) * (1.0 - Math.max(0, (h - 0.72) / 0.28)));
            // Tangential diamond facing inward toward the domain center + subtle glow halo.
            double tx = Math.cos(a) * size, tz = -Math.sin(a) * size;
            m.quad(x - tx, y, z - tz, x, y + size * 1.15, z, x + tx, y, z + tz, x, y - size * 1.15, z, col, alpha);
            // Secondary subtle horizontal glint for larger stars.
            if (i % 9 == 0) {
                m.quad(x - tx * 2.4, y, z - tz * 2.4, x, y + size * 0.35, z,
                       x + tx * 2.4, y, z + tz * 2.4, x, y - size * 0.35, z, col, alpha / 2);
            }
        }
    }

    private void line(double x, double z, double X, double Z, double width, int color, int alpha) {
        double length = Math.hypot(X - x, Z - z);
        double dx = (Z - z) * width / length, dz = (x - X) * width / length;
        quad(x - dx, 0, z - dz, x + dx, 0, z + dz, X + dx, 0, Z + dz, X - dx, 0, Z - dz, color, alpha);
    }

    static void astrolabe(ShrineMesh m) {
        int gold = 0xffd27d, violet = 0xc99eff;
        for (double radius : new double[]{0.19, 0.42, 0.61, 0.91, 1.0}) {
            for (int i = 0; i < 112; i++) {
                double a = i * Math.PI / 56.0, b = (i + 1) * Math.PI / 56.0;
                m.line(radius * Math.cos(a), radius * Math.sin(a), radius * Math.cos(b), radius * Math.sin(b),
                        radius == 0.42 ? 0.0024 : 0.0038, (radius == 0.61 || radius == 0.42) ? violet : gold, 232);
            }
        }
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36.0, x = Math.cos(a), z = Math.sin(a);
            m.line(x * 0.975, z * 0.975, x * (i % 6 == 0 ? 0.91 : 0.948), z * (i % 6 == 0 ? 0.91 : 0.948), 0.0028, gold, 220);
            if (i % 9 == 0) {
                double b = a + Math.PI * 0.75;
                m.line(x * 0.61, z * 0.61, Math.cos(b) * 0.61, Math.sin(b) * 0.61, 0.0028, violet, 200);
                m.line(x * 0.84, z * 0.84, x * 0.91, z * 0.91, 0.0085, gold, 235);
            }
        }
        m.line(-0.15, -0.08, 0.78, 0.42, 0.009, gold, 255);
    }
}
