package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap$Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;

public final class Hoi4TerrainProps506 {
    private Hoi4TerrainProps506() {}
    private static final Color SAVED_COLOR = new Color();

    private static final String VERTEX =
            "#ifdef GL_ES\nprecision highp float;\n#endif\n"
            + "attribute vec3 a_position;\n"
            + "attribute vec3 a_normal;\nattribute vec2 a_texCoord0;\n"
            + "attribute vec4 a_color;\n"
            + "uniform mat4 u_projTrans;\n"
            + "uniform vec2 u_mapOffset;\n"
            + "uniform vec3 u_sunDir;\nuniform vec4 u_sunGeo;\nuniform float u_mapHeight;\nuniform float u_winter;\n"
            + "varying mediump vec4 v_color;\n"
            + "varying mediump float v_snow;\nvarying mediump float v_relZ;\nvarying mediump float v_height;\nvarying mediump vec2 v_uv;\nvarying mediump float v_night;\n"
            + "void main(){\n"
            + " vec2 pos = a_position.xy + u_mapOffset;\n"
            + " float lat = clamp((0.5 - a_position.y / max(u_mapHeight, 1.0)) * 2.4, -1.35, 1.35);\n"
            + " v_snow = u_winter * smoothstep(0.62, 1.12, lat);\nfloat sunDot = sin(lat) * u_sunGeo.x + cos(lat) * u_sunGeo.y * cos(a_position.x * 6.2831853 / max(u_sunGeo.w, 1.0) + u_sunGeo.z);\n"
            + " v_night = 1.0 - smoothstep(-0.090, 0.025, sunDot);\n"
            + " v_uv = a_texCoord0;\n"
            + " pos.y -= a_position.z * 0.88;\n"
            + " pos.x += a_position.z * 0.28;\n"
            // Game_Render draws down from the map origin along negative batch Y.
            + " pos.y = -pos.y;\n"
            + " gl_Position = u_projTrans * vec4(pos, 0.0, 1.0);\n"
            + " float ndl = max(dot(normalize(a_normal), normalize(u_sunDir)), 0.0);\n"
            + " vec3 light = vec3(0.46, 0.49, 0.52) + ndl * vec3(0.74, 0.70, 0.62);\n"
            + " v_color = vec4(a_color.rgb * light, a_color.a); v_height = a_position.z; v_relZ = clamp(a_position.z / 8.0, 0.0, 1.0);\n"
            + "}";
    private static final String FRAGMENT =
            "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying mediump vec4 v_color;\n"
            + "varying mediump float v_snow;\nvarying mediump float v_relZ;\nvarying mediump float v_height;\nvarying mediump vec2 v_uv;\nvarying mediump float v_night;\n"
            + "uniform sampler2D u_texture;\nuniform float u_fade;\n"
            + "void main(){\n"
            + " vec4 tex = texture2D(u_texture, v_uv);\n"
            + " if (tex.a < 0.35) discard;\n"
            + " vec3 base = tex.rgb * v_color.rgb;\n"
            + " float luma = dot(base, vec3(0.299, 0.587, 0.114)); base = mix(vec3(luma), base, 0.78);\n"
            + " base *= v_color.a < 0.90 ? vec3(0.84, 0.90, 0.80) : vec3(0.90, 0.87, 0.82);\n"
            + " float ao = mix(0.60, 1.0, smoothstep(0.0, 0.45, v_relZ));\n"
            + " base *= ao;\n"
            + " float frost = v_snow * smoothstep(0.15, 0.65, v_relZ) * 0.62;\n"
            + " base = mix(base, vec3(0.86, 0.90, 0.95), frost);\n"
            + " vec3 c = base * mix(vec3(1.0), vec3(0.28, 0.35, 0.50), v_night);\n"
            + " if(v_color.a >= 0.95 && v_night > 0.10){\n"
            + "  float band = abs(fract(v_height / 3.0) - 0.5);\n"
            + "  float glow = (1.0 - smoothstep(0.07,0.24,band)) * smoothstep(0.10,1.0,v_night);\n"
            + "  c += vec3(1.0,0.68,0.26) * glow * 0.42 * smoothstep(0.12,0.32,v_relZ) * (1.0-smoothstep(0.72,1.0,v_relZ));\n"
            + " } gl_FragColor = vec4(c,u_fade * (v_color.a < 0.5 ? v_color.a : 1.0));\n"
            + "}";

    private static final ArrayList<Mesh> meshes = new ArrayList<Mesh>();
    private static final com.badlogic.gdx.math.Matrix4 TMP_MAT = new com.badlogic.gdx.math.Matrix4();
    private static ShaderProgram meshShader;
    private static Texture glow, atlas;
    private static float sinDec, cosDec, mapHeight;

    private static Builder builder;
    private static Object lastMap;
    private static float worldW, lastHeight, lastRealWidth;
    private static int lastFactor;
    private static float[] polygonX = new float[0];
    private static byte[] kinds = new byte[0];

    private static float wrapX(float x) {
        return x - (float)Math.floor(x / worldW) * worldW;
    }

    private static double polygonArea(Province p) {
        int n = p.getPointsSize();
        double x = polygonX[n-1], y = p.getPointsY(n-1), sum = 0;
        for (int i = 0; i < n; i++) {
            double u = polygonX[i], v = p.getPointsY(i);
            sum += x*v - u*y;
            x = u;
            y = v;
        }
        return Math.abs(sum)*0.5;
    }

    private static float edgeClearance(Province p, float px, float py) {
        int n = p.getPointsSize();
        if (n < 3) return 0f;
        double ax = polygonX[n-1], ay = p.getPointsY(n-1), best = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double bx = polygonX[i], by = p.getPointsY(i);
            double dx = bx-ax, dy = by-ay, len2 = dx*dx + dy*dy;
            double x = px-ax, y = py-ay;
            double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, (x*dx+y*dy)/len2));
            x -= t*dx;
            y -= t*dy;
            best = Math.min(best, x*x+y*y);
            ax = bx;
            ay = by;
        }
        return (float)Math.sqrt(best);
    }

    private static boolean containsPoint(Province p, float px, float py) {
        boolean inside = false;
        int n = p.getPointsSize();
        double x = polygonX[n-1], y = p.getPointsY(n-1);
        for (int k = 0; k < n; k++) {
            double u = polygonX[k], v = p.getPointsY(k);
            double cross = (px-x)*(v-y) - (py-y)*(u-x);
            if (cross == 0 && (px-x)*(px-u) <= 0 && (py-y)*(py-v) <= 0) return false;
            if ((y > py) != (v > py) && (cross < 0) == (v > y)) inside = !inside;
            x = u;
            y = v;
        }
        return inside;
    }
    private static Object context, game;
    private static Object glContext;
    private static final byte NONE = 0, CITY = 1, PORT = 3, TOWN = 2, FOREST = 4, JUNGLE = 5;
    // Model indices are zero-based, instance kinds are one-based.
    private static final byte BUNKER = 5;
    private static final byte BUNKER_KIND = BUNKER + 1;
    private static final byte FACTORY = 6;
    private static final byte FACTORY_KIND = FACTORY + 1;
    private static final float FACTORY_Z_SCALE = 0.40f;
    private static final float FACTORY_PROJECTION = FACTORY_Z_SCALE * (float)Math.hypot(0.28, 0.88);
    private static int buildingFrames;
    private static long buildingHash;
    private static int provincesSize, used;
    private static float[] lights;

    private static final IntBuffer GL_INT =
            ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asIntBuffer();

    private static void ensureLightCapacity(int extra) {
        int required = used + extra * 4;
        if (required > lights.length) {
            lights = Arrays.copyOf(lights, Math.max(required, lights.length * 2));
        }
    }

    // Only constructed when the map changes. Each triangle owns its flat normal.
    private static final class Builder {
        final float[] data = new float[24000 * 9];
        final Random random = new Random(506);
        int cursor;
        float nx, ny, nz, color, u, v;
        final float[][] vertices = new float[7][];
        final float[] footprint = new float[7];
        int[] triOrder = new int[0];
        float[] triDepth = new float[0];
        final char[][] indices = new char[7][];
        boolean textured;

        final float[] placedX = new float[18], placedY = new float[18], placedR = new float[18];
        float[] instX, instY, instScale;
        byte[] instType;
        boolean[] towers;
        long[] order;
        int count;

        void ensureInstanceCapacity(int required) {
            if (required <= instX.length) return;
            int capacity = Math.max(required, instX.length * 2);
            instX = Arrays.copyOf(instX, capacity);
            instY = Arrays.copyOf(instY, capacity);
            instScale = Arrays.copyOf(instScale, capacity);
            instType = Arrays.copyOf(instType, capacity);
            towers = Arrays.copyOf(towers, capacity);
            order = Arrays.copyOf(order, capacity);
        }

        void expand() {
            // Signed sortable float key, then insertion index for equal latitudes.
            for (int i = 0; i < count; i++) {
                int bits = Float.floatToIntBits(instY[i]);
                order[i] = ((long)(bits ^ ((bits >> 31) & 0x7fffffff)) << 32) | i;
            }
            Arrays.sort(order, 0, count);
            for (int j = 0; j < count; j++) {
                int i = (int)order[j];
                // Sorting interleaves provinces. Keep rotations stable across insertions.
                random.setSeed(((long)Float.floatToIntBits(instX[i]) << 32)
                        ^ Float.floatToIntBits(instY[i]) ^ instType[i]);
                if (textured) instance(instX[i], instY[i], instType[i], instScale[i]);
                else model(instX[i], instY[i], instType[i], towers[i], instScale[i]);
            }
        }

        Builder(int total) {
            int capacity = total * 4;
            instX = new float[capacity];
            instY = new float[capacity];
            instScale = new float[capacity];
            instType = new byte[capacity];
            towers = new boolean[capacity];
            order = new long[capacity];
            if (atlas != null) atlas.dispose();
            atlas = null;
            try {
                com.badlogic.gdx.files.FileHandle bin = Gdx.files.internal("hoi4_props/models.bin");
                com.badlogic.gdx.files.FileHandle png = Gdx.files.internal("hoi4_props/atlas.png");
                if (bin.exists() && png.exists()) {
                    try (java.io.DataInputStream in = new java.io.DataInputStream(
                            new java.io.BufferedInputStream(bin.read()))) {
                        int magic = in.readInt(), models = in.readInt();
                        if (magic != 0x48334431 || (models != 5 && models != 6 && models != 7))
                            throw new java.io.IOException("Invalid model header");
                        for (int i = 0; i < models; i++) {
                            int n = in.readInt(), count = in.readInt();
                            if (n < 3 || n > 65536 || count <= 0 || count % 3 != 0
                                    || count > 3000000) throw new java.io.IOException("Invalid model size");
                            float[] a = vertices[i] = new float[n*8];
                            for (int j = 0; j < a.length; j++) {
                                a[j] = in.readFloat();
                                if (Float.isInfinite(a[j]) || Float.isNaN(a[j]))
                                    throw new java.io.IOException("Invalid vertex");
                            }
                            // Packed models normalize the longest side, not the diagonal.
                            for (int j = 0; j < a.length; j += 8) {
                                float radius = (float)Math.hypot(a[j], a[j+1]);
                                // Bound the projected chimney for every possible instance rotation.
                                if (i == FACTORY) radius += Math.abs(a[j+2]) * FACTORY_PROJECTION;
                                footprint[i] = Math.max(footprint[i], radius);
                            }
                            char[] ix = indices[i] = new char[count];
                            for (int j = 0; j < count; j++) {
                                ix[j] = in.readChar();
                                if (ix[j] >= n) throw new java.io.IOException("Invalid index");
                            }
                        }
                    }
                    atlas = new Texture(png);
                    textured = true;
                    return;
                }
            } catch (Exception e) {
                if (Gdx.app != null) Gdx.app.error("Hoi4TerrainProps506", e.toString());
            }
            Pixmap white = new Pixmap(1, 1, Pixmap$Format.RGBA8888);
            try {
                white.drawPixel(0, 0, -1);
                atlas = new Texture(white);
            } finally {
                white.dispose();
            }
        }

        void instance(float x, float y, byte kind, float scale) {
            float zScale = (kind == CITY || kind == TOWN) ? 2.6f
                    : kind == PORT ? 1.8f : kind == FACTORY_KIND ? FACTORY_Z_SCALE : 2.2f;
            float[] a = vertices[kind-1];
            char[] ix = indices[kind-1];
            double angle = random.nextDouble() * 2 * Math.PI;
            float c = (float)Math.cos(angle), s = (float)Math.sin(angle);
            // Packed alpha distinguishes lit settlements, unlit buildings and vegetation.
            boolean windows = kind == CITY || kind == TOWN || kind == PORT;
            color = Color.toFloatBits(1f, 1f, 1f, windows ? 0.99f : kind >= BUNKER_KIND ? 0.92f : 0.80f);
            int count = ix.length / 3;
            if (triOrder.length < count) {
                triOrder = new int[count];
                triDepth = new float[count];
            }
            // Translation and uniform positive scale preserve the depth order.
            for (int i = 0; i < count; i++) {
                int base = i * 3;
                int p = ix[base]*8, q = ix[base+1]*8, r = ix[base+2]*8;
                float cy = (s*(a[p]+a[q]+a[r]) + c*(a[p+1]+a[q+1]+a[r+1])) / 3f;
                float cz = zScale*(a[p+2]+a[q+2]+a[r+2]) / 3f;
                float depth = cy + cz * 0.35f;
                int k = i;
                while (k > 0 && triDepth[k-1] > depth) {
                    triDepth[k] = triDepth[k-1];
                    triOrder[k] = triOrder[k-1];
                    k--;
                }
                triDepth[k] = depth;
                triOrder[k] = base;
            }
            for (int i = 0; i < ix.length; i++) {
                if (cursor == data.length) flush();
                int j = ix[triOrder[i/3] + i%3]*8;
                nx = c*a[j+3] - s*a[j+4];
                ny = s*a[j+3] + c*a[j+4];
                nz = a[j+5] / zScale;
                u = a[j+6];
                v = a[j+7];
                vertex(x + scale*(c*a[j]-s*a[j+1]), y + scale*(s*a[j]+c*a[j+1]), scale*zScale*a[j+2]);
            }
        }

        void vertex(float x, float y, float z) {
            data[cursor++] = x;
            data[cursor++] = y;
            data[cursor++] = z;
            data[cursor++] = nx;
            data[cursor++] = ny;
            data[cursor++] = nz;
            data[cursor++] = u;
            data[cursor++] = v;
            data[cursor++] = color;
        }

        void flush() {
            if (cursor == 0) return;
            VertexAttributes layout = new VertexAttributes(new VertexAttribute[] {
                    VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0), VertexAttribute.ColorPacked()});
            Mesh mesh = new Mesh(true, cursor / 9, 0, layout);
            meshes.add(mesh);
            mesh.setVertices(data, 0, cursor);
            cursor = 0;
        }

        void model(float x, float y, byte terrain, boolean tower, float scale) {
            boolean city = terrain == CITY, port = terrain == PORT;
            boolean building = city || port || terrain == TOWN;
            boolean jungle = terrain == JUNGLE;
            if (cursor + (building ? 33 : 15) * 9 > data.length) flush();
            float size = random.nextFloat(), height = random.nextFloat();
            float r, h;
            if (city) {
                r = 3f + size * 2.2f;
                h = tower ? 25f + height * 3f : 14f + height * 10f;
            } else if (port) {
                r = 2.8f + size * 1.8f;
                h = 11f + height * 9f;
            } else if (building) {
                r = 2.4f + size * 1.4f;
                h = 8f + height * 6f;
            } else {
                r = jungle ? 4.6f + size : 3.6f + size;
                h = 12f + height * 10f;
            }
            float rx = port ? 4f + size * 0.6f : r;
            float fit = Math.min(1f, scale * 0.5f / (float)Math.sqrt(rx*rx + r*r));
            rx *= fit;
            r *= fit;
            h *= fit;
            float inv = 1f / (float) Math.sqrt(h * h + r * r);
            // Ground shadow extends southeast from the footprint diagonal.
            nx = ny = 0f;
            nz = 1f;
            color = Color.toFloatBits(0.03f, 0.04f, 0.06f, 0.40f);
            vertex(x-rx, y+r, 0);
            vertex(x+rx, y-r, 0);
            float sx = rx+h*0.42f, sy = r+h*0.29f;
            float shadow = Math.min(1f, scale * 0.5f / (float)Math.sqrt(sx*sx+sy*sy));
            vertex(x+sx*shadow, y+sy*shadow, 0);
            float tone = random.nextFloat() * 0.08f;
            if (building) {
                color = port ? Color.toFloatBits(0.52f, 0.56f, 0.60f + tone, 0.99f)
                        : Color.toFloatBits(0.61f + tone, 0.56f + tone, 0.49f + tone, 0.99f);
            } else {
                color = jungle ? Color.toFloatBits(0.09f, 0.28f + tone, 0.13f, 0.8f)
                        : Color.toFloatBits(0.14f, 0.35f + tone, 0.29f, 0.8f);
            }
            // Back faces first, then the two faces toward the oblique camera.
            for (int side = 0; side < 4; side++) {
                int dx = side == 1 ? 1 : side == 3 ? -1 : 0;
                int dy = side == 0 ? -1 : side == 2 ? 1 : 0;
                float ax = x + (dx + dy) * rx, ay = y + (dy - dx) * r;
                float bx = x + (dx - dy) * rx, by = y + (dy + dx) * r;
                nx = building ? dx : dx * h * inv;
                ny = building ? dy : dy * h * inv;
                nz = building ? 0f : r * inv;
                vertex(ax, ay, 0);
                vertex(bx, by, 0);
                if (building) {
                    vertex(bx, by, h);
                    vertex(ax, ay, 0);
                    vertex(bx, by, h);
                    vertex(ax, ay, h);
                } else {
                    vertex(x, y, h);
                }
            }
            if (!building) return;
            nx = ny = 0;
            nz = 1;
            color = random.nextBoolean() ? Color.toFloatBits(0.59f, 0.31f, 0.21f, 0.99f)
                    : Color.toFloatBits(0.34f, 0.39f, 0.45f, 0.99f);
            vertex(x-rx, y-r, h);
            vertex(x+rx, y-r, h);
            vertex(x+rx, y+r, h);
            vertex(x-rx, y-r, h);
            vertex(x+rx, y+r, h);
            vertex(x-rx, y+r, h);
        }

        // A scanline just above the lowest vertex intersects any nondegenerate
        // integer polygon. Pick the midpoint of its first interior interval.
        float interiorX(Province p, float y, float centerX) {
            double left = Double.MAX_VALUE, right = Double.MAX_VALUE;
            int n = p.getPointsSize();
            for (int k = 0, j = n - 1; k < n; j = k++) {
                double ay = p.getPointsY(j), by = p.getPointsY(k);
                if ((ay > y) == (by > y)) continue;
                double x = polygonX[j] + (y - ay) * (polygonX[k] - polygonX[j]) / (by - ay);
                if (x < left) {
                    right = left;
                    left = x;
                } else if (x < right) right = x;
            }
            return right == Double.MAX_VALUE ? centerX : (float)((left + right) * 0.5);
        }

        void cluster(Province p, byte terrain, int bunkers, int factories, int docks) {
            int buildings = bunkers + factories + docks;
            boolean city = terrain == CITY, port = terrain == PORT;
            boolean town = terrain == TOWN;
            int n = p.getPointsSize();
            if (polygonX.length < n) polygonX = new float[n];
            float left = polygonX[0] = p.getPointsX(0), right = left;
            for (int k = 1; k < n; k++) {
                float x = p.getPointsX(k);
                while (x - polygonX[k-1] > worldW * 0.5f) x -= worldW;
                while (polygonX[k-1] - x > worldW * 0.5f) x += worldW;
                polygonX[k] = x;
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            float dx = right - left, dy = p.getMaxY()-p.getMinY();
            float centerX = p.getCenterX();
            centerX += Math.round(((left + right) * 0.5f - centerX) / worldW) * worldW;
            if (centerX < left || centerX > right) centerX = (left + right) * 0.5f;
            if (dx <= 0 || dy <= 0) return;
            if (dx < 6 || dy < 6 || polygonArea(p) < 28f) {
                if (buildings == 0) return;
                city = port = town = false;
                terrain = NONE;
            }
            int placed = 0, buildingsPlaced = 0;
            int groups = terrain == NONE ? 0 : city ? 7+random.nextInt(6) : port ? 4+random.nextInt(4)
                    : town ? 3+random.nextInt(3) : 5+random.nextInt(5);
            ensureInstanceCapacity(count + groups + buildings);
            float spacing = city || port || town ? 0.62f : 0.68f;
            int lamps = city ? 32+random.nextInt(17) : port ? 22+random.nextInt(13)
                    : town ? 10+random.nextInt(9) : 0;
            ensureLightCapacity(lamps);
            for (int i = -buildings; i < groups+lamps; i++) {
                boolean building = i < 0;
                boolean bunker = building && i + buildings < bunkers;
                boolean firstBunker = bunker && buildingsPlaced == 0;
                boolean factory = building && !bunker && i < -docks;
                byte kind = bunker ? BUNKER_KIND : factory ? FACTORY_KIND : building ? PORT : terrain;
                boolean cityCore = city && !building && i < 2;
                boolean core = i >= groups && i-groups < Math.round(lamps*0.35f);
                float bestX = 0f, bestY = 0f, bestClear = -1f;
                candidates:
                for (int attempt = 0; attempt < (firstBunker ? 97 : building ? 96 : i < groups ? 24 : 14); attempt++) {
                    boolean center = i == -buildings && attempt == 0;
                    boolean nearCenter = cityCore && attempt < 12;
                    float x = center ? centerX : nearCenter
                            ? centerX + (random.nextFloat()-0.5f)*0.5f*dx
                            : left+random.nextFloat()*dx;
                    float y = center ? p.getCenterY() : nearCenter
                            ? p.getCenterY() + (random.nextFloat()-0.5f)*0.5f*dy
                            : p.getMinY()+random.nextFloat()*dy;
                    if (core && attempt < 10) {
                        x = centerX + (x-centerX)*0.38f;
                        y = p.getCenterY() + (y-p.getCenterY())*0.38f;
                    }
                    boolean fallback = firstBunker && attempt == 96;
                    if (fallback) {
                        y = bestClear >= 0f ? bestY : p.getMinY() + 0.5f;
                        x = bestClear >= 0f ? bestX : interiorX(p, y, centerX);
                    }
                    if (!containsPoint(p,x,y)) continue;
                    float clear = edgeClearance(p,x,y);
                    if (i < groups) {
                        if (firstBunker && clear > bestClear) {
                            bestX = x;
                            bestY = y;
                            bestClear = clear;
                        }
                        if (!firstBunker && clear < 2.2f) continue;
                        float t = random.nextFloat();
                        float size = bunker ? 9f+5f*t : factory ? 10f+5f*t
                                : building ? 10f+4f*t : cityCore ? 16+8*t : city ? 10+7*t
                                : town ? 9+6*t : port ? 11+7*t : 17+9*t;
                        float radius = textured ? Math.max(footprint[kind-1], 0.5f) : 0.5f;
                        float maxFit = (factory ? clear - 0.5f : clear) / radius;
                        float s = Math.min(size, maxFit);
                        // Only the best interior point may host a sub-3 first bunker.
                        if (!(s > 0f) || (!fallback && s < (firstBunker ? 3f : bunker ? 9f : 4.5f))) continue;
                        float rNew = Math.min(clear, s * radius);
                        for (int k = 0; k < placed; k++) {
                            float a = x-placedX[k], b = y-placedY[k];
                            float gap = (rNew + placedR[k]) * (building || k < buildingsPlaced ? 1f : spacing);
                            if (a*a+b*b < gap*gap) continue candidates;
                        }
                        placedX[placed] = x;
                        instX[count] = wrapX(x);
                        placedY[placed] = instY[count] = y;
                        placedR[placed++] = rNew;
                        instScale[count] = s;
                        instType[count] = kind;
                        if (building) buildingsPlaced++;
                        towers[count++] = cityCore;
                    } else {
                        if (clear < 1.6f) continue;
                        float r = city ? 3.5f+random.nextFloat()*4f
                                : port ? 3f+random.nextFloat()*3.4f : 2.4f+random.nextFloat()*2.4f;
                        r *= core ? 1.12f : 0.65f;
                        lights[used++] = wrapX(x);
                        lights[used++] = y;
                        lights[used++] = Math.min(r, clear * 0.90f);
                        lights[used++] = core ? 1.15f : 0.72f;
                    }
                    break;
                }
            }
        }
    }

    private static byte classify(String tag) {
        if ("citi".equals(tag)) return CITY;
        if ("港口".equals(tag)) return PORT;
        if ("小镇".equals(tag)) return TOWN;
        if ("森林".equals(tag)) return FOREST;
        if ("丛林".equals(tag)) return JUNGLE;
        return NONE;
    }

    // Use the same capped counts for cache checks and placement.
    private static long scanProvinces(int total, boolean place) {
        Builder b = builder;
        boolean hasFactory = b.textured && b.vertices[FACTORY] != null;
        boolean hasBunker = b.textured && b.vertices[BUNKER] != null;
        int size = CFG.terrainTypesManager.getTerrainsSize();
        if (kinds.length != size) kinds = new byte[size];
        for (int id = 0; id < size; id++) {
            kinds[id] = classify(CFG.terrainTypesManager.getTag(id));
        }
        long hash = 17;
        for (int i = 0; i < total; i++) {
            Province p = CFG.game.getProvince(i);
            if (p == null || p.getSeaProvince() || p.getPointsSize() < 3) continue;
            int id = p.getTerrainTypeID();
            byte kind = id >= 0 && id < kinds.length ? kinds[id] : NONE;
            int bunkerLvl = Math.max(0, p.getLevelOfBunker()) + Math.max(0, p.getLevelOfFort());
            long indLvl = Math.max(0L, p.getLevelOfWorkshop()) + Math.max(0, p.getLevelOfSupply());
            int bunkers = hasBunker && bunkerLvl > 0 ? Math.min(3, 1 + bunkerLvl / 2) : 0;
            int factories = hasFactory ? (int)Math.min(2L, indLvl) : 0;
            int docks = kind != PORT && p.getLevelOfPort() > 0 ? 1 : 0;
            hash = hash * 1000003L + i;
            hash = hash * 1000003L + id;
            hash = hash * 1000003L + kind * 24 + bunkers * 6 + factories * 2 + docks;
            if (!place) continue;
            if (kind != NONE || bunkers + factories + docks > 0) {
                b.random.setSeed(506L ^ (i * 0x9e3779b9L));
                b.cluster(p, kind, bunkers, factories, docks);
            }
        }
        return hash;
    }

    private static void rebuild(int total, float width, float realWidth, int factor) {
        game = null;
        clearMeshes(true);
        worldW = width;
        if (lights == null) lights = new float[144];
        used = buildingFrames = 0;
        if (builder == null) builder = new Builder(total);
        Builder b = builder;
        b.count = b.cursor = 0;
        buildingHash = scanProvinces(total, true);
        lastMap = CFG.map;
        lastHeight = mapHeight;
        lastRealWidth = realWidth;
        lastFactor = factor;
        b.expand();
        b.flush();
        provincesSize = total;
        game = CFG.game;
    }

    static void invalidateGlow() {
        // The new context may already have reused the old texture name.
        glow = null;
    }

    private static Texture createGlow() {
        Pixmap p = new Pixmap(64, 64, Pixmap$Format.RGBA8888);
        try {
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    float dx = x - 31.5f, dy = y - 31.5f;
                    float d = (dx * dx + dy * dy) / 1024f;
                    float fade = 1.0f / (1.0f + 10.0f * d);
                    float t = Math.min(1f, (float) Math.sqrt(d));
                    int green = Math.round(224 - 70 * t), blue = Math.round(128 - 82 * t);
                    int alpha = Math.round(255f * fade * Math.min(1f, (1f - t) * 8f));
                    p.drawPixel(x, y, 0xff000000 | (green << 16) | (blue << 8) | alpha);
                }
            }
            return new Texture(p);
        } finally {
            p.dispose();
        }
    }

    private static float fade(float scale, float start) {
        float t = Math.max(0f, Math.min(1f, (scale - start) / 0.06f));
        return t * t * (3f - 2f * t);
    }

    private static void drawUrbanLights(SpriteBatch batch, float ox, float oy,
                                        float width, float scale, float sunPhi) {
        if (used == 0) return;
        if (glow != null && !Gdx.gl.glIsTexture(glow.getTextureObjectHandle())) invalidateGlow();
        if (glow == null) glow = createGlow();
        float right = CFG.GAME_WIDTH / scale, bottom = CFG.GAME_HEIGHT / scale;
        SAVED_COLOR.set(batch.getColor());
        try {
            float opacity = scale >= 0.35f ? 0.78f : 0.55f + 0.23f * (scale - 0.16f) / 0.19f;
            opacity *= fade(scale, 0.16f);

            for (int i = 0; i < used; i += 4) {
                float y = lights[i+1] + oy, r = lights[i+2];
                if (y < -r || y > bottom + r) continue;
                float x = lights[i] + ox;
                x -= (float) Math.floor((x + r) / width) * width;
                if (x > right + r) continue;
                double lat = Math.max(-1.35, Math.min(1.35, (0.5-lights[i+1]/(double)mapHeight)*2.4));
                double dot = Math.sin(lat)*sinDec + Math.cos(lat)*cosDec
                        * Math.cos(lights[i]*6.2831853/width + sunPhi);
                float t = (float)Math.max(0, Math.min(1, (dot+0.090)/0.115));
                float localNight = 1f-t*t*(3f-2f*t);
                if (localNight <= 0.01f) continue;
                batch.setColor(1f, 1f, 1f, opacity * localNight * lights[i+3]);
                for (; x <= right + r; x += width) {
                    batch.draw(glow, x-r, -y-r, r*2, r*2);
                }
            }
        } finally {
            batch.setColor(SAVED_COLOR);
        }
    }

    private static int glValue(GL20 gl, int name) {
        GL_INT.clear();
        gl.glGetIntegerv(name, GL_INT);
        return GL_INT.get(0);
    }

    private static void restoreFlag(GL20 gl, int flag, boolean enabled) {
        if (enabled) gl.glEnable(flag);
        else gl.glDisable(flag);
    }

    private static void renderMeshes(SpriteBatch batch, float ox, float oy,
                                     float width, float scale, float sunPhi, float winter) {

        if (meshShader == null) {
            meshShader = new ShaderProgram(VERTEX, FRAGMENT);
            if (!meshShader.isCompiled() && Gdx.app != null) {
                Gdx.app.error("Hoi4TerrainProps506", meshShader.getLog());
            }
        }

        // SpriteBatch.end itself changes blending.
        GL20 gl = Gdx.gl;
        boolean blend = gl.glIsEnabled(GL20.GL_BLEND);
        boolean depth = gl.glIsEnabled(GL20.GL_DEPTH_TEST);
        boolean cull = gl.glIsEnabled(GL20.GL_CULL_FACE);
        int srcRGB = glValue(gl, GL20.GL_BLEND_SRC_RGB);
        int dstRGB = glValue(gl, GL20.GL_BLEND_DST_RGB);
        int srcAlpha = glValue(gl, GL20.GL_BLEND_SRC_ALPHA);
        int dstAlpha = glValue(gl, GL20.GL_BLEND_DST_ALPHA);
        int savedActiveTex = glValue(gl, GL20.GL_ACTIVE_TEXTURE);
        int savedTex2d = glValue(gl, GL20.GL_TEXTURE_BINDING_2D);
        gl.glActiveTexture(GL20.GL_TEXTURE0);
        int unitZero = savedActiveTex == GL20.GL_TEXTURE0 ? savedTex2d
                : glValue(gl, GL20.GL_TEXTURE_BINDING_2D);
        try {
            int total = CFG.game.getProvincesSize();
            int factor = CFG.map.getMapBG().getMapScale();
            float realWidth = CFG.map.getMapBG().getWidth_Real();
            if (game != CFG.game || total != provincesSize || lastMap != CFG.map
                    || width != worldW || lastHeight != mapHeight || lastFactor != factor
                    || lastRealWidth != realWidth) rebuild(total, width, realWidth, factor);
            else if (++buildingFrames >= 30) {
                buildingFrames = 0;
                if (scanProvinces(total, false) != buildingHash) rebuild(total, width, realWidth, factor);
            }
            if (scale >= 0.18f && !meshes.isEmpty() && meshShader.isCompiled()) {
                batch.end();
                try {
                    gl.glDisable(GL20.GL_DEPTH_TEST);
                    gl.glDisable(GL20.GL_CULL_FACE);
                    gl.glEnable(GL20.GL_BLEND);
                    gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                    meshShader.bind();
                    TMP_MAT.set(batch.getProjectionMatrix()).mul(batch.getTransformMatrix());
                    meshShader.setUniformMatrix("u_projTrans", TMP_MAT);
                    meshShader.setUniformf("u_sunDir", -0.80f, -0.55f, 0.65f);
                    atlas.bind(0);
                    meshShader.setUniformi("u_texture", 0);
                    meshShader.setUniformf("u_sunGeo", sinDec, cosDec, sunPhi, width);
                    meshShader.setUniformf("u_fade", fade(scale, 0.18f));
                    meshShader.setUniformf("u_winter", winter);
                    meshShader.setUniformf("u_mapHeight", mapHeight);
                    double w = width;
                    double normOx = ox - Math.floor((double) ox / w) * w;
                    float baseOffset = (float) (normOx - 2.0 * w);
                    float maxOffset = CFG.GAME_WIDTH / scale + 64f;
                    for (float offset = baseOffset; offset <= maxOffset; offset += width) {
                        if (offset + width < -64f) continue;
                        meshShader.setUniformf("u_mapOffset", offset, oy);
                        for (int i = 0; i < meshes.size(); i++) {
                            meshes.get(i).render(meshShader, GL20.GL_TRIANGLES);
                        }
                    }
                } finally {
                    batch.begin();
                }
            }
            drawUrbanLights(batch, ox, oy, width, scale, sunPhi);
            batch.flush();
        } finally {
            if (savedActiveTex != GL20.GL_TEXTURE0) {
                gl.glActiveTexture(GL20.GL_TEXTURE0);
                gl.glBindTexture(GL20.GL_TEXTURE_2D, unitZero);
            }
            gl.glActiveTexture(savedActiveTex);
            gl.glBindTexture(GL20.GL_TEXTURE_2D, savedTex2d);
            gl.glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
            restoreFlag(gl, GL20.GL_BLEND, blend);
            restoreFlag(gl, GL20.GL_DEPTH_TEST, depth);
            restoreFlag(gl, GL20.GL_CULL_FACE, cull);
        }
    }

    public static void draw(SpriteBatch batch) {
        if (context != Gdx.app || glContext != Gdx.gl) {
            reset(false);
            context = Gdx.app;
            glContext = Gdx.gl;
        }
        if (context == null || Gdx.gl == null || CFG.game == null || CFG.map == null
                || CFG.terrainTypesManager == null || batch == null) return;
        float scale = CFG.map.getMapScale().getCurrentScale();
        if (scale < 0.16f) return;
        float width = CFG.map.getMapBG().getWidth();
        float realWidth = CFG.map.getMapBG().getWidth_Real();
        if (width <= 0f || realWidth <= 0f) return;
        mapHeight = Math.max(1, CFG.map.getMapBG().getHeight());
        sinDec = Light397.sunSinDec();
        cosDec = Light397.sunCosDec();
        double c0 = Light397.hourCos(0.0);
        double c90 = Light397.hourCos(realWidth * 0.25);
        float sunPhi = (float) Math.atan2(-c90, c0);
        float ox = CFG.map.getMapCoordinates().getPosX();
        float oy = CFG.map.getMapCoordinates().getPosY();
        int m = Game_Calendar.currentMonth;
        float winter = m == 1 ? 1.0f : m == 2 ? 0.90f : m == 12 ? 0.72f
                : m == 3 ? 0.38f : m == 11 ? 0.28f : 0.0f;
        renderMeshes(batch, ox, oy, width, scale, sunPhi, winter);
    }

    private static void clearMeshes(boolean release) {
        if (release) {
            for (int i = 0; i < meshes.size(); i++) meshes.get(i).dispose();
        }
        meshes.clear();
    }

    public static void dispose() {
        reset(context != null && context == Gdx.app && glContext != null && glContext == Gdx.gl);
    }

    private static void reset(boolean release) {
        clearMeshes(release);
        if (release && meshShader != null) meshShader.dispose();
        if (release && glow != null) glow.dispose();
        if (release && atlas != null) atlas.dispose();
        atlas = null;
        builder = null;
        lastMap = null;
        meshShader = null;
        glow = null;
        lights = null;
        used = provincesSize = 0;
        context = glContext = game = null;
    }
}
