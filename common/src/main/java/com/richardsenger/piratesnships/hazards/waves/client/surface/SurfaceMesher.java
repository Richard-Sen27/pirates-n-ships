package com.richardsenger.piratesnships.hazards.waves.client.surface;

import org.jetbrains.annotations.Nullable;

/**
 * Builds the sea-surface mesh of one frame (WAV3). Pure: the world comes in through {@link Cells}, the vertices go out
 * through {@link Sink}, so the mesh, its LOD seams and its cost are tested without a client. One instance keeps its
 * scratch arrays from frame to frame.
 *
 * <h2>Per ring ({@link SurfaceLod})</h2>
 * <ol>
 *   <li>the wave height at every grid vertex of the ring's outer square ({@link SurfaceWaves#fillGrid});</li>
 *   <li>which cells are drawn: a 1-block cell when its column is a sea cell, a coarse cell when any of its columns
 *       is;</li>
 *   <li>every vertex: still top + wave × the fade of its own corner, the smallest fade of the four 1-block columns
 *       around it ({@link SurfaceRules#cornerFade}), in every ring (WAV5). So a vertex lies at the same height whichever
 *       ring draws it: a coarse cell over a coast follows the depth fade of its corners instead of lying flat, and the
 *       vertices on a ring border match the finer ring's (no step at a beach); a corner touching land stays still.</li>
 *   <li>one quad per drawn cell (far ring first, near last, a rough back-to-front order for the translucency), its
 *       underside too with {@code surface_underside}.</li>
 * </ol>
 *
 * <h2>Obstacles and the shore (WAV8)</h2>
 * An obstacle column (a post or a wreck in the sea, {@link SurfaceRules}) comes from {@link Cells#depth} as a negative
 * depth: it is drawn like a sea cell with the fade of the water round it, so the surface runs over it at the wave height
 * and the block hides it inside. In the near ring, a vertex touching a run-up column ({@link Cells#runupDistance}) takes
 * {@link ShoreRules#vertexOffset}, and after the near ring's cells every run-up cell whose sheet stands above its ground
 * gets a wash quad (whitened on a breaking sea), and every one a crest covered within {@code wet_fade_ticks} a dark,
 * fading wet quad on the sand ({@link WetBand}). The ring's edge vertices keep the plain rule, so the ring borders still
 * match.
 *
 * <h2>Seams</h2>
 * On a ring boundary a coarse cell edge meets {@code coarse / fine} fine edges whose inner vertices need not lie on the
 * coarse edge's straight line: a slit opens. Every fine boundary edge whose two cells are both drawn gets a vertical
 * strip from the fine edge to the coarse line (both faces), which closes the slit exactly.
 *
 * <h2>Vertices</h2>
 * Top quads run (x0,z0) (x0,z1) (x1,z1) (x1,z0) like vanilla's water top, u along x and v along z. The texture
 * coordinates are world-space blocks ({@link #textureU}): the mesh is drawn with a repeating copy of the water frame
 * ({@link SeaFrameTexture}), so every ring shows one texture tile per block like vanilla's water, whatever its cell size
 * (WAV5; WAV3 stretched the atlas sprite over a coarse cell). The skirts use the same top-down mapping. The underside
 * runs the other way round.
 */
public final class SurfaceMesher {

    /** The world, as the mesher sees it. Coordinates are block coordinates; cells are aligned to their size. */
    public interface Cells {
        /** Water depth of the column at (x, z) if it is a sea cell ({@link SurfaceRules}), else 0. */
        int depth(int x, int z);

        /** Whether any column of the {@code size × size} cell at (x, z) is a sea cell. */
        boolean anySea(int x, int z, int size);

        /** Water colour (0xRRGGBB) of the column at (x, z). */
        int color(int x, int z);

        /** Packed light of the column at (x, z). */
        int light(int x, int z);

        /** Whether the 1-block cell at (x, z) lies wholly inside a dry hull (not drawn). */
        default boolean dry(int x, int z) {
            return false;
        }

        /** Distance of a run-up column at (x, z) from the waterline (1..{@code shore_runup_blocks}), 0 if it is none. */
        default int runupDistance(int x, int z) {
            return 0;
        }

        /** Height of a run-up column's ground top above the still level [blocks] (NaN if it is none). */
        default float groundRise(int x, int z) {
            return Float.NaN;
        }
    }

    /** Receives the vertices (world coordinates), four per quad. */
    @FunctionalInterface
    public interface Sink {
        void vertex(double x, double y, double z, int rgb, float u, float v, int light, boolean up);

        /** A vertex with its own opacity (0..255; the wash and the wet sand, WAV8); the plain one is opaque (255). */
        default void vertex(double x, double y, double z, int rgb, int alpha, float u, float v, int light, boolean up) {
            vertex(x, y, z, rgb, u, v, light, up);
        }
    }

    /** Frustum test of a horizontal area {@code [minX, maxX) × [minZ, maxZ)} at the surface. */
    @FunctionalInterface
    public interface Visibility {
        boolean visible(int minX, int minZ, int maxX, int maxZ);

        Visibility ALL = (a, b, c, d) -> true;
    }

    /**
     * @param baseY     still top of the sea ({@link SurfaceRules#stillTop})
     * @param fullDepth {@code surface_full_depth}
     * @param underside also emit every top quad's underside
     * @param originX   block x whose west edge has u = 0 (any whole block near the camera, keeping the floats small)
     * @param originZ   block z whose north edge has v = 0
     * @param runup     the wash at the shore (WAV8), {@link ShoreRules.Runup#OFF} for none
     */
    public record Params(double baseY, int fullDepth, boolean underside, int originX, int originZ, ShoreRules.Runup runup) {

        public Params(double baseY, int fullDepth, boolean underside, int originX, int originZ) {
            this(baseY, fullDepth, underside, originX, originZ, ShoreRules.Runup.OFF);
        }
    }

    /** Opacity of the wet band on sand that a crest has just left. */
    static final int WET_ALPHA = 110;
    /** Share of the water colour the wet band keeps (it darkens the sand). */
    static final double WET_KEEP = 0.35;
    /** The wet band lies this far above the ground, against z-fighting [blocks]. */
    static final double WET_LIFT = 0.004;

    /**
     * The texture coordinate of world block coordinate {@code coord} (x for u, z for v): one repeat of the texture per
     * block, the same in every ring. The origin only shifts by whole repeats, so it does not move the pattern.
     */
    public static float textureU(int coord, int origin) {
        return coord - origin;
    }

    /** What one build emitted. */
    public record Stats(int cells, int seams, int vertices) {
    }

    /** Side of a visibility tile for rings with cells smaller than it [blocks]. */
    static final int TILE = 16;

    private static final class Scratch {
        SurfaceLod.Ring ring;
        int cps, nv;
        double[] wave = new double[0];
        double[] height = new double[0];
        double[] fade = new double[0];
        boolean[] any = new boolean[0];
        byte[] run = new byte[0];
        float[] rise = new float[0];
        byte[] tiles = new byte[0];
        int tileX, tileZ, tilesPerSide;

        void size(SurfaceLod.Ring r) {
            ring = r;
            cps = r.cellsPerSide();
            nv = cps + 1;
            if (wave.length < nv * nv) {
                wave = new double[nv * nv];
                height = new double[nv * nv];
            }
            if (fade.length < cps * cps) {
                fade = new double[cps * cps];
                any = new boolean[cps * cps];
                run = new byte[cps * cps];
                rise = new float[cps * cps];
            }
            tileX = Math.floorDiv(r.outer().minX(), TILE) * TILE;
            tileZ = Math.floorDiv(r.outer().minZ(), TILE) * TILE;
            tilesPerSide = (r.outer().maxX() - tileX + TILE - 1) / TILE + 1;
            int t = tilesPerSide * tilesPerSide;
            if (tiles.length < t) {
                tiles = new byte[t];
            }
            java.util.Arrays.fill(tiles, 0, t, (byte) 0);
        }

        int cellIndex(int x, int z) {
            return ((z - ring.outer().minZ()) / ring.cell()) * cps + (x - ring.outer().minX()) / ring.cell();
        }

        double heightAt(int x, int z) {
            return height[((z - ring.outer().minZ()) / ring.cell()) * nv + (x - ring.outer().minX()) / ring.cell()];
        }

        boolean visible(int x, int z, Visibility vis) {
            int cell = ring.cell();
            if (cell >= TILE) {
                return vis.visible(x, z, x + cell, z + cell);
            }
            int tx = Math.floorDiv(x - tileX, TILE), tz = Math.floorDiv(z - tileZ, TILE);
            int i = tz * tilesPerSide + tx;
            if (tiles[i] == 0) {
                int ax = tileX + tx * TILE, az = tileZ + tz * TILE;
                tiles[i] = vis.visible(ax, az, ax + TILE, az + TILE) ? (byte) 1 : (byte) 2;
            }
            return tiles[i] == 1;
        }
    }

    private final Scratch[] scratch = {new Scratch(), new Scratch(), new Scratch()};
    private final WetBand wet = new WetBand();
    private int cellsOut, seamsOut, verticesOut, runupOut, wetOut, builds;

    /** Builds the frame's mesh into {@code sink}. */
    public Stats build(SurfaceLod.Layout layout, Cells cells, SurfaceWaves waves, Params p, Visibility vis, Sink sink) {
        cellsOut = seamsOut = verticesOut = runupOut = wetOut = 0;
        Scratch near = prepare(scratch[0], layout.near(), cells, waves, p);
        Scratch mid = prepare(scratch[1], layout.mid(), cells, waves, p);
        Scratch far = layout.far() == null ? null : prepare(scratch[2], layout.far(), cells, waves, p);
        if (far != null) {
            emitCells(far, cells, p, vis, sink);
            emitSeams(mid, far, cells, p, vis, sink);
        }
        emitCells(mid, cells, p, vis, sink);
        emitSeams(near, mid, cells, p, vis, sink);
        emitCells(near, cells, p, vis, sink);
        if (p.runup().on()) {
            emitRunup(near, cells, p, vis, sink);
            if (++builds % 200 == 0) {
                wet.prune(p.runup().time(), p.runup().wetFadeTicks());
            }
        }
        return new Stats(cellsOut, seamsOut, verticesOut);
    }

    /** Wash quads of the last build (tests). */
    int lastRunupCells() {
        return runupOut;
    }

    /** Wet-band quads of the last build (tests). */
    int lastWetCells() {
        return wetOut;
    }

    /** Forgets the wet sand (another level). */
    void clearWet() {
        wet.clear();
    }

    private static Scratch prepare(Scratch s, SurfaceLod.Ring ring, Cells cells, SurfaceWaves waves, Params p) {
        s.size(ring);
        int cell = ring.cell();
        int minX = ring.outer().minX(), minZ = ring.outer().minZ();
        boolean runup = cell == 1 && p.runup().on();
        waves.fillGrid(minX, minZ, cell, s.nv, s.wave);
        for (int cz = 0; cz < s.cps; cz++) {
            for (int cx = 0; cx < s.cps; cx++) {
                int x = minX + cx * cell, z = minZ + cz * cell;
                int i = cz * s.cps + cx;
                if (cell == 1) {
                    int d = cells.depth(x, z);
                    s.any[i] = d != 0; // a sea cell, or an obstacle column (negative, WAV8)
                    s.fade[i] = SurfaceRules.cellFade(d, p.fullDepth());
                    if (runup) {
                        int r = d == 0 ? cells.runupDistance(x, z) : 0;
                        float rise = r > 0 ? cells.groundRise(x, z) : Float.NaN;
                        boolean ok = r > 0 && r <= p.runup().blocks() && SurfaceRules.isRunupGround(rise, p.runup().maxRise());
                        s.run[i] = ok ? (byte) r : 0;
                        s.rise[i] = ok ? rise : Float.NaN;
                    }
                } else {
                    s.any[i] = cells.anySea(x, z, cell);
                }
            }
        }
        for (int vz = 0; vz < s.nv; vz++) {
            for (int vx = 0; vx < s.nv; vx++) {
                double f;
                boolean edge = vx == 0 || vz == 0 || vx == s.nv - 1 || vz == s.nv - 1;
                if (cell == 1 && !edge) { // the four 1-block cells around the vertex are its corner's columns
                    f = 1.0;
                    int dist = Integer.MAX_VALUE;
                    boolean sand = false;
                    double rise = 0.0;
                    for (int dz = -1; dz <= 0; dz++) {
                        for (int dx = -1; dx <= 0; dx++) {
                            int c = (vz + dz) * s.cps + vx + dx; // inner vertex: all four cells lie in the ring
                            f = Math.min(f, s.fade[c]);
                            if (!runup) {
                                continue;
                            }
                            if (s.run[c] > 0) { // blocks from the waterline: the sea side of a run-up column r lies r − 1 out
                                sand = true;
                                dist = Math.min(dist, s.run[c]);
                                rise = Math.max(rise, s.rise[c]);
                            } else if (s.any[c]) {
                                dist = 0; // on the waterline
                            }
                        }
                    }
                    if (sand) { // WAV8: the vertex touches sand the crests wash over
                        double share = ShoreRules.runupShare(dist, p.runup().blocks(), rise);
                        int v = vz * s.nv + vx;
                        s.height[v] = p.baseY() + ShoreRules.vertexOffset(s.wave[v], f, share, p.runup().strength());
                        continue;
                    }
                } else { // a coarse vertex, or one on the ring's edge whose outer columns are not the ring's cells
                    int x = minX + vx * cell, z = minZ + vz * cell;
                    f = SurfaceRules.cornerFade(cells.depth(x - 1, z - 1), cells.depth(x, z - 1), cells.depth(x - 1, z),
                            cells.depth(x, z), p.fullDepth());
                }
                int v = vz * s.nv + vx;
                s.height[v] = p.baseY() + s.wave[v] * f;
            }
        }
        return s;
    }

    /** The wash sheets and the wet sand over the near ring's run-up cells (WAV8). */
    private void emitRunup(Scratch s, Cells cells, Params p, Visibility vis, Sink sink) {
        SurfaceLod.Ring ring = s.ring;
        int minX = ring.outer().minX(), minZ = ring.outer().minZ();
        ShoreRules.Runup r = p.runup();
        for (int cz = 1; cz < s.cps - 1; cz++) { // the outermost cells have edge vertices without the run-up
            for (int cx = 1; cx < s.cps - 1; cx++) {
                int i = cz * s.cps + cx;
                if (s.run[i] <= 0) {
                    continue;
                }
                int x0 = minX + cx, z0 = minZ + cz;
                if (!s.visible(x0, z0, vis)) {
                    continue;
                }
                double ground = p.baseY() + s.rise[i];
                double h00 = s.height[cz * s.nv + cx], h10 = s.height[cz * s.nv + cx + 1];
                double h01 = s.height[(cz + 1) * s.nv + cx], h11 = s.height[(cz + 1) * s.nv + cx + 1];
                double top = Math.max(Math.max(h00, h10), Math.max(h01, h11));
                int rgb = cells.color(x0, z0), light = cells.light(x0, z0);
                float u0 = textureU(x0, p.originX()), u1 = textureU(x0 + 1, p.originX());
                float v0 = textureU(z0, p.originZ()), v1 = textureU(z0 + 1, p.originZ());
                if (top > ground + ShoreRules.MIN_SHEET) {
                    wet.cover(x0, z0, r.time());
                    int c = mix(rgb, 0xFFFFFF, ShoreRules.whiteShare(top - ground, r.whiten()));
                    sink.vertex(x0, h00, z0, c, 255, u0, v0, light, true);
                    sink.vertex(x0, h01, z0 + 1, c, 255, u0, v1, light, true);
                    sink.vertex(x0 + 1, h11, z0 + 1, c, 255, u1, v1, light, true);
                    sink.vertex(x0 + 1, h10, z0, c, 255, u1, v0, light, true);
                    verticesOut += 4;
                    runupOut++;
                    continue;
                }
                int alpha = (int) Math.round(WET_ALPHA * ShoreRules.wetness(wet.since(x0, z0, r.time()), r.wetFadeTicks()));
                if (alpha <= 0) {
                    continue;
                }
                int c = mix(rgb, 0x000000, 1.0 - WET_KEEP);
                double y = ground + WET_LIFT;
                sink.vertex(x0, y, z0, c, alpha, u0, v0, light, true);
                sink.vertex(x0, y, z0 + 1, c, alpha, u0, v1, light, true);
                sink.vertex(x0 + 1, y, z0 + 1, c, alpha, u1, v1, light, true);
                sink.vertex(x0 + 1, y, z0, c, alpha, u1, v0, light, true);
                verticesOut += 4;
                wetOut++;
            }
        }
    }

    /** {@code a} blended toward {@code b} by {@code t} (0..1), per channel. */
    static int mix(int a, int b, double t) {
        if (t <= 0.0) {
            return a;
        }
        double k = Math.min(1.0, t);
        int r = (int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k);
        int g = (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k);
        int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return r << 16 | g << 8 | bl;
    }

    private void emitCells(Scratch s, Cells cells, Params p, Visibility vis, Sink sink) {
        SurfaceLod.Ring ring = s.ring;
        int cell = ring.cell();
        int minX = ring.outer().minX(), minZ = ring.outer().minZ();
        SurfaceLod.Square hole = ring.hole();
        for (int cz = 0; cz < s.cps; cz++) {
            for (int cx = 0; cx < s.cps; cx++) {
                int i = cz * s.cps + cx;
                if (!s.any[i]) {
                    continue;
                }
                int x0 = minX + cx * cell, z0 = minZ + cz * cell;
                if (hole != null && hole.containsCell(x0, z0, cell)) {
                    continue;
                }
                if (cell == 1 && cells.dry(x0, z0)) {
                    continue;
                }
                if (!s.visible(x0, z0, vis)) {
                    continue;
                }
                int x1 = x0 + cell, z1 = z0 + cell;
                double h00 = s.height[cz * s.nv + cx], h10 = s.height[cz * s.nv + cx + 1];
                double h01 = s.height[(cz + 1) * s.nv + cx], h11 = s.height[(cz + 1) * s.nv + cx + 1];
                int half = cell / 2;
                int rgb = cells.color(x0 + half, z0 + half), light = cells.light(x0 + half, z0 + half);
                float u0 = textureU(x0, p.originX()), u1 = textureU(x1, p.originX());
                float v0 = textureU(z0, p.originZ()), v1 = textureU(z1, p.originZ());
                sink.vertex(x0, h00, z0, rgb, u0, v0, light, true);
                sink.vertex(x0, h01, z1, rgb, u0, v1, light, true);
                sink.vertex(x1, h11, z1, rgb, u1, v1, light, true);
                sink.vertex(x1, h10, z0, rgb, u1, v0, light, true);
                verticesOut += 4;
                if (p.underside()) {
                    sink.vertex(x0, h00, z0, rgb, u0, v0, light, false);
                    sink.vertex(x1, h10, z0, rgb, u1, v0, light, false);
                    sink.vertex(x1, h11, z1, rgb, u1, v1, light, false);
                    sink.vertex(x0, h01, z1, rgb, u0, v1, light, false);
                    verticesOut += 4;
                }
                cellsOut++;
            }
        }
    }

    /** The skirts between the fine ring {@code f} and the coarse ring {@code c} around it (along {@code f}'s outer square). */
    private void emitSeams(Scratch f, Scratch c, Cells cells, Params p, Visibility vis, Sink sink) {
        SurfaceLod.Square b = f.ring.outer();
        int s = f.ring.cell(), big = c.ring.cell();
        for (int u = b.minZ(); u < b.maxZ(); u += s) {
            seam(f, c, cells, p, vis, sink, b.minX(), u, true, b.minX(), u, b.minX() - big);  // west
            seam(f, c, cells, p, vis, sink, b.maxX(), u, true, b.maxX() - s, u, b.maxX());    // east
        }
        for (int u = b.minX(); u < b.maxX(); u += s) {
            seam(f, c, cells, p, vis, sink, u, b.minZ(), false, u, b.minZ(), b.minZ() - big); // north
            seam(f, c, cells, p, vis, sink, u, b.maxZ(), false, u, b.maxZ() - s, b.maxZ());   // south
        }
    }

    /**
     * One skirt along the fine edge from {@code (ex, ez)} running {@code s} blocks along z ({@code alongZ}) or x.
     * {@code (fx, fz)} is the fine cell inside; {@code coarseCross} the coarse cell's coordinate across the edge (x for
     * an edge along z, z for one along x).
     */
    private void seam(Scratch f, Scratch c, Cells cells, Params p, Visibility vis, Sink sink, int ex, int ez, boolean alongZ,
                      int fx, int fz, int coarseCross) {
        int s = f.ring.cell(), big = c.ring.cell();
        if (!f.any[f.cellIndex(fx, fz)]) {
            return;
        }
        int along = alongZ ? ez : ex;
        int coarseAlong = Math.floorDiv(along, big) * big;
        int ccx = alongZ ? coarseCross : coarseAlong, ccz = alongZ ? coarseAlong : coarseCross;
        if (!c.ring.hasCell(ccx, ccz) || !c.any[c.cellIndex(ccx, ccz)]) {
            return;
        }
        if (!f.visible(fx, fz, vis)) {
            return;
        }
        int ax0 = ex, az0 = ez, ax1 = alongZ ? ex : ex + s, az1 = alongZ ? ez + s : ez;
        double hf0 = f.heightAt(ax0, az0), hf1 = f.heightAt(ax1, az1);
        int cx0 = alongZ ? ex : coarseAlong, cz0 = alongZ ? coarseAlong : ez;
        int cx1 = alongZ ? ex : coarseAlong + big, cz1 = alongZ ? coarseAlong + big : ez;
        double hc0 = c.heightAt(cx0, cz0), hc1 = c.heightAt(cx1, cz1);
        double t0 = (along - coarseAlong) / (double) big, t1 = (along + s - coarseAlong) / (double) big;
        double hl0 = hc0 + (hc1 - hc0) * t0, hl1 = hc0 + (hc1 - hc0) * t1;
        if (Math.abs(hf0 - hl0) < 1.0e-4 && Math.abs(hf1 - hl1) < 1.0e-4) {
            return;
        }
        int rgb = cells.color(fx + s / 2, fz + s / 2), light = cells.light(fx + s / 2, fz + s / 2);
        // the top-down mapping of the surface next to it: the skirt continues the cells' tiles
        float ua = textureU(ax0, p.originX()), ub = textureU(ax1, p.originX());
        float va = textureU(az0, p.originZ()), vb = textureU(az1, p.originZ());
        sink.vertex(ax0, hf0, az0, rgb, ua, va, light, true);
        sink.vertex(ax1, hf1, az1, rgb, ub, vb, light, true);
        sink.vertex(ax1, hl1, az1, rgb, ub, vb, light, true);
        sink.vertex(ax0, hl0, az0, rgb, ua, va, light, true);
        sink.vertex(ax0, hl0, az0, rgb, ua, va, light, false);
        sink.vertex(ax1, hl1, az1, rgb, ub, vb, light, false);
        sink.vertex(ax1, hf1, az1, rgb, ub, vb, light, false);
        sink.vertex(ax0, hf0, az0, rgb, ua, va, light, false);
        verticesOut += 8;
        seamsOut++;
    }

    /** Height of the mesh at block corner (x, z) of the last build's near ring, or NaN outside it (tests, foam). */
    public double nearCornerHeight(int x, int z) {
        return ringCornerHeight(0, x, z);
    }

    /**
     * Height of the last build's vertex at (x, z) of ring {@code ring} (0 near, 1 mid, 2 far), or NaN when (x, z) is not
     * one of that ring's grid vertices (tests).
     */
    double ringCornerHeight(int ring, int x, int z) {
        Scratch s = scratch[ring];
        if (s.ring == null || !inside(s.ring.outer(), x, z)) {
            return Double.NaN;
        }
        int cell = s.ring.cell();
        if (Math.floorMod(x - s.ring.outer().minX(), cell) != 0 || Math.floorMod(z - s.ring.outer().minZ(), cell) != 0) {
            return Double.NaN;
        }
        return s.heightAt(x, z);
    }

    private static boolean inside(@Nullable SurfaceLod.Square q, int x, int z) {
        return q != null && x >= q.minX() && z >= q.minZ() && x <= q.maxX() && z <= q.maxZ();
    }
}
