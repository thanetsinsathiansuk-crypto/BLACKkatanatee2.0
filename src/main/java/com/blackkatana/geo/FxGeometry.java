package com.blackkatana.geo;

import java.util.Random;

import static com.blackkatana.geo.Geo.*;

/** เอฟเฟกต์ 3D ล้วน: คลื่นดาบ รอยฟัน และระเบิด (หน่วยเป็นบล็อก) */
public final class FxGeometry {
    private FxGeometry() {}

    public static float waveDepth(float width) { return Math.min(width * 0.3f, 9f); }

    /** คลื่นดาบพระจันทร์เสี้ยวปลายแหลม หน้าคลื่นอยู่ที่ z=0 พุ่งไปทาง +Z */
    public static void wave(Sink s, float width, float time, float alpha, int detail) {
        crescent(s, "fx/wave_core", width, 1.0f, 1.0f, 0, argb(alpha, 0xFFFFFF), detail, time);
        crescent(s, "fx/wave_glow", width * 1.04f, 1.35f, 1.45f, 0.15f, argb(alpha * 0.6f, 0xFFFFFF), detail, time);
        float d = waveDepth(width);
        // คมเรืองแสงด้านหน้า
        float[][] edge = new float[detail + 1][];
        for (int i = 0; i <= detail; i++) {
            float t = -1 + 2f * i / detail;
            edge[i] = p(t * width / 2, 0, -d * t * t + 0.04f);
        }
        for (int i = 0; i < detail; i++) {
            float t0 = -1 + 2f * i / detail, t1 = -1 + 2f * (i + 1) / detail;
            float h0 = 0.16f * (1 - t0 * t0), h1 = 0.16f * (1 - t1 * t1);
            face(s, "fx/wave_edge", true, add(edge[i], p(0, 1, 0), h0), add(edge[i + 1], p(0, 1, 0), h1),
                    add(edge[i + 1], p(0, 1, 0), -h1), add(edge[i], p(0, 1, 0), -h0), argb(alpha, 0xFFFFFF));
        }
        // หนามพลังงานด้านหลังคลื่น
        for (int i = 2; i < detail - 1; i += 2) {
            float t = -1 + 2f * i / detail, k = 1 - t * t;
            float flick = 0.7f + 0.3f * (float) Math.sin(time * 0.9f + i * 2.1f);
            float[] base = p(t * width / 2, (i % 4 == 0 ? 0.15f : -0.15f) * k, -d * t * t - thickness(width, t) * 0.8f);
            float[] tip = p(t * width / 2 * 1.06f, base[1] * 2.6f, base[2] - 2.6f * k * flick);
            spike(s, "fx/wave_core", true, base, tip, 0.18f * k, argb(alpha, 0xFFFFFF));
            spike(s, "fx/wave_edge", true, base, add(tip, p(0, 0, 1), 1.0f * k), 0.05f * k, argb(alpha * 0.85f, 0xFFFFFF));
        }
        if (detail >= 16) energy(s, width, time, alpha, detail);
        // ออร่าชั้นนอก
        crescent(s, "fx/blast_shell", width * 1.08f, 2.4f, 1.8f, 0.4f, argb(alpha * 0.22f, 0xFFFFFF), Math.max(8, detail / 2), time);
        // ภาพติดตา
        for (int g = 1; g <= 3; g++)
            crescent(s, "fx/wave_glow", width * (1 - 0.1f * g), 0.7f, 0.6f, -g * 1.5f,
                    argb(alpha * (0.45f - g * 0.11f), 0xFFFFFF), Math.max(8, detail / 2), time);
    }

    /** เกลียวพลังงาน สายฟ้าเกาะคมดาบ และสะเก็ดคริสตัลตามหลังคลื่น */
    private static void energy(Sink s, float width, float time, float alpha, int detail) {
        float d = waveDepth(width);
        int n = detail;
        for (int strand = 0; strand < 2; strand++) {
            float[][] path = new float[n + 1][];
            for (int i = 0; i <= n; i++) {
                float t = -1 + 2f * i / n, k = 1 - t * t;
                float a = t * width * 0.35f - time * 0.8f + strand * (float) Math.PI;
                float r = 1.3f * k + 0.1f;
                path[i] = p(t * width / 2, (float) Math.sin(a) * r, -d * t * t - 0.5f + (float) Math.cos(a) * r);
            }
            tube(s, "fx/wave_edge", true, path, 0.09f, 0.09f, 4, argb(alpha * 0.9f, 0xFFFFFF));
        }
        Random zap = new Random((long) (time / 2) * 341L);
        for (int b = 0; b < 4; b++) {
            float start = -0.95f + zap.nextFloat() * 1.5f;
            float[][] path = new float[7][];
            for (int i = 0; i < 7; i++) {
                float t = Math.min(1, start + i * 0.07f);
                path[i] = p(t * width / 2, (zap.nextFloat() - 0.5f) * 2.2f, -d * t * t + (zap.nextFloat() - 0.3f) * 1.6f);
            }
            tube(s, "fx/lightning", true, path, 0.10f, 0.03f, 4, argb(alpha, 0xFFFFFF));
        }
        Random r = new Random(99);
        for (int i = 0; i < 24; i++) {
            float t = r.nextFloat() * 1.9f - 0.95f;
            float drift = (r.nextFloat() * 8 + time * (0.25f + r.nextFloat() * 0.3f)) % 8;
            float size = (0.12f + r.nextFloat() * 0.25f) * (1 - drift / 8);
            float x = t * width / 2, y = (r.nextFloat() - 0.5f) * 3, z = -d * t * t - 1.5f - drift;
            spike(s, "fx/wave_edge", true, p(x, y, z), p(x, y, z + size * 3), size * 0.5f, argb(alpha, 0xFFFFFF));
            spike(s, "fx/wave_core", true, p(x, y, z), p(x, y, z - size * 5), size * 0.5f, argb(alpha, 0xFFFFFF));
        }
    }

    /** แตกกระจายเมื่อคลื่นสุดระยะ age 0..1 */
    public static void burst(Sink s, float width, float age) {
        float alpha = 1 - age, d = waveDepth(width);
        Random r = new Random(17);
        for (int i = 0; i < 36; i++) {
            float t = r.nextFloat() * 2 - 1;
            float[] at = p(t * width / 2, 0, -d * t * t);
            float[] dir = randomDir(r);
            float[] base = add(at, dir, age * 7), tip = add(at, dir, age * 7 + 2.5f * alpha);
            spike(s, i % 2 == 0 ? "fx/wave_edge" : "fx/wave_core", true, base, tip, 0.3f * alpha, argb(alpha, 0xFFFFFF));
        }
    }

    /** ออร่าตอนชักดาบ จุด (0,0,0) อยู่ที่เท้าผู้เล่น progress 0..1 */
    public static void aura(Sink s, float time, float progress) {
        float power = 0.35f + 0.65f * progress;
        // วงเวทที่พื้นและวงโคจรรอบตัว
        ring(s, 2.0f + 3.5f * power, 0.10f, 0, time * 0.05f, 0.9f);
        ring(s, 1.4f + 2.0f * power, 0.07f, 0, -time * 0.09f, 0.9f);
        for (int i = 0; i < 3; i++) {
            float[][] orbit = new float[33][];
            float tilt = 0.5f + i * 0.9f, spin = time * (0.09f + i * 0.03f), r = 1.5f + i * 0.45f * power;
            for (int k = 0; k <= 32; k++) {
                float a = TAU * k / 32;
                float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
                float y = z * (float) Math.sin(tilt), z2 = z * (float) Math.cos(tilt);
                orbit[k] = p(x * (float) Math.cos(spin) - z2 * (float) Math.sin(spin), 1 + y,
                        x * (float) Math.sin(spin) + z2 * (float) Math.cos(spin));
            }
            tube(s, "fx/wave_edge", true, orbit, 0.035f, 0.035f, 4, argb(0.85f, 0xFFFFFF));
        }
        // ใบมีดพลังงานหมุนรอบตัว
        for (int i = 0; i < 12; i++) {
            float a = TAU * i / 12 + time * 0.07f, r = 2.4f + 2.2f * power;
            float y = 1 + (float) Math.sin(time * 0.15f + i) * 0.7f;
            float[] base = p((float) Math.cos(a) * r, y, (float) Math.sin(a) * r);
            spike(s, "fx/wave_core", true, base, add(base, p(0, 1, 0), 2.2f * power), 0.18f * power, -1);
            spike(s, "fx/wave_edge", true, base, add(base, p(0, 1, 0), -1.0f * power), 0.12f * power, -1);
        }
        // เกลียวพลังพุ่งขึ้น
        for (int strand = 0; strand < 4; strand++) {
            float[][] path = new float[24][];
            for (int i = 0; i < 24; i++) {
                float h = i / 23f, a = h * 7 - time * 0.3f + strand * TAU / 4;
                float r = 0.9f + h * 1.8f * power;
                path[i] = p((float) Math.cos(a) * r, h * 9 * power, (float) Math.sin(a) * r);
            }
            tube(s, "fx/blast_shell", true, path, 0.22f * power, 0.02f, 5, argb(0.8f, 0xFFFFFF));
        }
        // สายฟ้า
        Random zap = new Random((long) (time / 2) * 77L);
        for (int b = 0; b < 3 + (int) (progress * 7); b++) {
            float a = zap.nextFloat() * TAU, r = 2 + zap.nextFloat() * 5 * power;
            float[][] path = new float[7][];
            for (int i = 0; i < 7; i++) {
                float h = i / 6f;
                path[i] = p((float) Math.cos(a) * r * h + (zap.nextFloat() - 0.5f) * 0.8f,
                        1 + (1 - h) * 0.2f - h + (zap.nextFloat() - 0.5f) * 0.9f,
                        (float) Math.sin(a) * r * h + (zap.nextFloat() - 0.5f) * 0.8f);
            }
            tube(s, "fx/lightning", true, path, 0.06f, 0.02f, 4, -1);
        }
        // เศษหินลอยขึ้นจากพื้น
        Random r = new Random(5);
        for (int i = 0; i < 40; i++) {
            float a = r.nextFloat() * TAU, dist = 2 + r.nextFloat() * 7;
            float y = (r.nextFloat() * 8 + time * (0.04f + r.nextFloat() * 0.08f)) % 8;
            float size = (0.05f + r.nextFloat() * 0.18f) * power;
            tumblingCube(s, (float) Math.cos(a) * dist, y, (float) Math.sin(a) * dist, size, time * 0.1f + i);
        }
    }

    private static float thickness(float width, float t) {
        return Math.min(3.2f, 0.5f + width * 0.07f) * (float) Math.pow(Math.max(0, 1 - t * t), 0.85);
    }

    private static void crescent(Sink s, String tex, float width, float hScale, float tScale, float zShift,
                                 int color, int detail, float time) {
        float d = waveDepth(width);
        float[][] prev = null;
        for (int i = 0; i <= detail; i++) {
            float t = -1 + 2f * i / detail;
            float x = t * width / 2, z = -d * t * t + zShift;
            float h = 0.5f * hScale * (float) Math.max(0, 1 - Math.pow(Math.abs(t), 1.6));
            float th = thickness(width, t) * tScale;
            float[][] ring = {p(x, 0, z), p(x, h, z - th * 0.35f), p(x, 0, z - th), p(x, -h, z - th * 0.35f)};
            if (prev != null) {
                float v0 = (i - 1) * 0.25f - time * 0.08f;
                v0 -= (float) Math.floor(v0);
                bridge(s, tex, true, prev, ring, v0, v0 + 0.25f, color);
            }
            prev = ring;
        }
    }

    /** รอยฟันโค้งรอบตัว progress 0..1 อยู่ในระนาบ XZ หน้า = +Z */
    public static void slashArc(Sink s, float radius, float progress) {
        float alpha = 1 - progress * progress;
        float head = -1.9f + 3.8f * Math.min(1, progress * 2.2f);
        float[][] prev = null;
        for (int i = 0; i <= 24; i++) {
            float t = i / 24f, a = -1.9f + (head + 1.9f) * t;
            float w = radius * 0.32f * (float) Math.sin(Math.PI * Math.min(0.98f, t * 0.9f));
            float c = (float) Math.cos(a), sn = (float) Math.sin(a);
            float[][] ring = {p(sn * radius, 0, c * radius), p(sn * (radius - w * 0.5f), 0.09f * t, c * (radius - w * 0.5f)),
                    p(sn * (radius - w), 0, c * (radius - w)), p(sn * (radius - w * 0.5f), -0.09f * t, c * (radius - w * 0.5f))};
            if (prev != null) {
                bridge(s, "fx/wave_core", true, prev, ring, t, t + 0.1f, argb(alpha, 0xFFFFFF));
                face(s, "fx/wave_edge", true, p(prev[0][0] * 1.04f, 0, prev[0][2] * 1.04f),
                        p(ring[0][0] * 1.04f, 0, ring[0][2] * 1.04f), ring[0], prev[0], argb(alpha * t, 0xFFFFFF));
            }
            prev = ring;
        }
    }

    private static float easeOut(float t) {
        float i = 1 - Math.max(0, Math.min(1, t));
        return 1 - i * i * i;
    }

    /** ระเบิดยักษ์ 3D: แกนดำ เปลือกพลังงาน วงคลื่นกระแทก หนาม เสาพลัง สายฟ้า เศษหิน */
    public static void explosion(Sink s, float radius, float age, float duration, long seed) {
        float t = age / duration;
        if (t >= 1) return;
        float fade = t < 0.55f ? 1 : 1 - (t - 0.55f) / 0.45f;
        float grow = easeOut(t * 2.2f);
        Random r = new Random(seed);

        sphere(s, "fx/blast_core", radius * 0.45f * grow, age * 0.02f, argb(fade, 0xFFFFFF), 24, 14);
        sphere(s, "fx/blast_shell", radius * 0.68f * grow, -age * 0.035f, argb(fade * 0.75f, 0xFFFFFF), 28, 16);
        sphere(s, "fx/blast_shell", radius * easeOut(t * 1.3f), age * 0.015f, argb(fade * 0.35f, 0xFFFFFF), 32, 18);

        ring(s, radius * 1.25f * easeOut(t * 1.4f), 2.6f, 0, 0, fade);
        ring(s, radius * 0.95f * easeOut(t * 1.7f), 1.5f, 0.55f, age * 0.03f, fade);
        ring(s, radius * 0.95f * easeOut(t * 1.7f), 1.5f, -0.55f, -age * 0.03f, fade);

        for (int i = 0; i < 90; i++) {
            float[] dir = randomDir(r);
            float len = radius * (0.55f + r.nextFloat() * 0.6f) * grow;
            float[] base = add(p(0, 0, 0), dir, len * 0.3f), tip = add(p(0, 0, 0), dir, len);
            spike(s, i % 3 == 0 ? "fx/wave_edge" : "fx/blast_core", true, base, tip,
                    radius * (i % 3 == 0 ? 0.008f : 0.028f) * fade, argb(fade, 0xFFFFFF));
        }
        // เสาพลังงานพุ่งขึ้นฟ้า
        float h = radius * 2.2f * easeOut(t * 2.5f), pr = radius * 0.11f * fade;
        cylinder(s, "fx/blast_core", true, 0, -radius * 0.3f, h, 0, pr, pr, 16, argb(fade * 0.9f, 0xFFFFFF));
        cylinder(s, "fx/blast_shell", true, 0, -radius * 0.3f, h * 1.05f, 0, pr * 1.8f, pr * 1.8f, 16, argb(fade * 0.45f, 0xFFFFFF));
        // สายฟ้า
        Random zap = new Random(seed + (int) (age / 3));
        for (int i = 0; i < 16; i++) {
            float[] dir = randomDir(zap);
            float[][] path = new float[9][];
            for (int k = 0; k < 9; k++) {
                float d = radius * grow * k / 8f, j = k == 0 ? 0 : radius * 0.07f;
                path[k] = p(dir[0] * d + (zap.nextFloat() - 0.5f) * j, dir[1] * d + (zap.nextFloat() - 0.5f) * j,
                        dir[2] * d + (zap.nextFloat() - 0.5f) * j);
            }
            tube(s, "fx/lightning", true, path, 0.55f * fade, 0.08f, 4, argb(fade, 0xFFFFFF));
        }
        // เศษหินปลิว
        for (int i = 0; i < 180; i++) {
            float[] dir = randomDir(r);
            float speed = radius * (0.4f + r.nextFloat() * 0.9f);
            float d = speed * easeOut(t * 1.2f);
            float x = dir[0] * d, y = Math.abs(dir[1]) * d + radius * 0.5f * t - radius * 0.9f * t * t, z = dir[2] * d;
            float size = (0.25f + r.nextFloat() * r.nextFloat() * 1.8f) * fade;
            tumblingCube(s, x, y, z, size, age * (0.1f + r.nextFloat() * 0.2f) + i);
        }
    }

    private static float[] randomDir(Random r) {
        float y = r.nextFloat() * 1.6f - 0.6f, a = r.nextFloat() * TAU;
        y = Math.max(-1, Math.min(1, y));
        float h = (float) Math.sqrt(1 - y * y);
        return p((float) Math.cos(a) * h, y, (float) Math.sin(a) * h);
    }

    private static void tumblingCube(Sink s, float x, float y, float z, float h, float a) {
        float c = (float) Math.cos(a), sn = (float) Math.sin(a);
        float[][] q = new float[8][];
        for (int i = 0; i < 8; i++) {
            float px = (i & 1) == 0 ? -h : h, py = (i & 2) == 0 ? -h : h, pz = (i & 4) == 0 ? -h : h;
            float rx = px * c - py * sn, ry = px * sn + py * c;
            q[i] = p(x + rx, y + ry * c - pz * sn, z + ry * sn + pz * c);
        }
        int[][] f = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] k : f) face(s, "fx/debris", true, q[k[0]], q[k[1]], q[k[2]], q[k[3]], -1);
    }

    private static void sphere(Sink s, String tex, float r, float spin, int color, int lon, int lat) {
        float[][] prev = null;
        for (int i = 0; i <= lat; i++) {
            float phi = (float) Math.PI * i / lat - (float) Math.PI / 2;
            float[][] ring = new float[lon][];
            for (int k = 0; k < lon; k++) {
                float a = TAU * k / lon + spin;
                float bump = 1 + 0.07f * (float) Math.sin(k * 3.7f + i * 2.3f + spin * 9);
                float rr = r * bump;
                ring[k] = p((float) (Math.cos(phi) * Math.cos(a)) * rr, (float) Math.sin(phi) * rr,
                        (float) (Math.cos(phi) * Math.sin(a)) * rr);
            }
            if (prev != null) bridge(s, tex, true, prev, ring, (i - 1) / (float) lat, i / (float) lat, color);
            prev = ring;
        }
    }

    private static void ring(Sink s, float r, float thick, float tilt, float spin, float alpha) {
        float[][] prev = null;
        float ct = (float) Math.cos(tilt), st = (float) Math.sin(tilt), cs = (float) Math.cos(spin), ss = (float) Math.sin(spin);
        for (int i = 0; i <= 48; i++) {
            float a = TAU * i / 48, c = (float) Math.cos(a), sn = (float) Math.sin(a);
            float[][] cur = new float[4][];
            float[][] prof = {{thick, 0}, {0, thick * 0.6f}, {-thick * 2, 0}, {0, -thick * 0.6f}};
            for (int k = 0; k < 4; k++) {
                float rr = r + prof[k][0], x = c * rr, y = prof[k][1], z = sn * rr;
                float y2 = y * ct - z * st, z2 = y * st + z * ct;
                cur[k] = p(x * cs - z2 * ss, y2, x * ss + z2 * cs);
            }
            if (prev != null) bridge(s, "fx/shockwave", true, prev, cur, 0, 1, argb(alpha, 0xFFFFFF));
            prev = cur;
        }
    }
}
