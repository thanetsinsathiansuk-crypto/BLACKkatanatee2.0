package com.blackkatana.client;

import com.blackkatana.BlackKatana;
import com.blackkatana.Config;
import com.blackkatana.geo.FxGeometry;
import com.blackkatana.item.KatanaItem;
import com.blackkatana.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** สถานะเอฟเฟกต์ฝั่ง client และการวาดในโลก */
public final class ClientFx {
    private ClientFx() {}

    private static final int BLAST_TICKS = 110;

    private static final class WaveFx {
        final Net.WaveMsg msg;
        int age;
        WaveFx(Net.WaveMsg msg) { this.msg = msg; }
    }

    private static final class Blast {
        final Net.ExplodeMsg msg;
        int age;
        Blast(Net.ExplodeMsg msg) { this.msg = msg; }
    }

    public static final class Anim {
        final int type;
        int age;
        Anim(int type) { this.type = type; }
        float progress() {
            return Math.min(1, (age + Minecraft.getInstance().getFrameTime()) / length(type));
        }
        static int length(int type) { return type == 2 ? 12 : 8; }
    }

    private static final class Burst {
        final Net.WaveMsg msg;
        int age;
        Burst(Net.WaveMsg msg) { this.msg = msg; }
    }

    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final int BURST_TICKS = 10;
    private static final Map<Integer, WaveFx> WAVES = new LinkedHashMap<>();
    private static final List<Blast> BLASTS = new ArrayList<>();
    private static final Map<Integer, Anim> ANIMS = new HashMap<>();

    public static void addWave(Net.WaveMsg msg) {
        WAVES.put(msg.id(), new WaveFx(msg));
    }

    public static void addExplosion(Net.ExplodeMsg msg) {
        WAVES.remove(msg.waveId());
        BLASTS.add(new Blast(msg));
    }

    public static void anim(Net.AnimMsg msg) {
        Minecraft mc = Minecraft.getInstance();
        boolean self = mc.player != null && mc.player.getId() == msg.entityId();
        if (msg.type() == 3) {
            if (self) Cutscene.start();
        } else if (msg.type() == 4) {
            if (self) Cutscene.stop();
        } else {
            ANIMS.put(msg.entityId(), new Anim(msg.type()));
        }
    }

    public static Anim anim(int entityId) {
        return ANIMS.get(entityId);
    }

    public static void clear() {
        WAVES.clear();
        BLASTS.clear();
        ANIMS.clear();
        BURSTS.clear();
    }

    public static void tick() {
        BURSTS.removeIf(b -> ++b.age >= BURST_TICKS);
        WAVES.values().removeIf(w -> {
            boolean done = ++w.age * w.msg.speed() > w.msg.range() + w.msg.speed();
            if (done && BURSTS.size() < 30) BURSTS.add(new Burst(w.msg));
            return done;
        });
        BLASTS.removeIf(b -> ++b.age > BLAST_TICKS);
        ANIMS.values().removeIf(a -> ++a.age > Anim.length(a.type));
    }

    /** แรงสั่นของกล้องจากระเบิด */
    public static float shake(Vec3 camera) {
        float s = 0;
        for (Blast b : BLASTS) {
            double dist = camera.distanceTo(new Vec3(b.msg.x(), b.msg.y(), b.msg.z()));
            float near = (float) Math.max(0, 1 - dist / (b.msg.radius() * 2.5));
            s += near * Math.max(0, 1 - b.age / 50f) * 4;
        }
        return Math.min(6, s);
    }

    private static boolean isDrawing(AbstractClientPlayer player) {
        ItemStack stack = player.getMainHandItem();
        return stack.is(BlackKatana.KATANA.get()) && KatanaItem.state(stack) == KatanaItem.DRAWING;
    }

    public static void render(PoseStack pose, Vec3 camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        boolean drawing = mc.level.players().stream().anyMatch(ClientFx::isDrawing);
        if (WAVES.isEmpty() && BLASTS.isEmpty() && ANIMS.isEmpty() && BURSTS.isEmpty() && !drawing) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        McSink sink = new McSink(pose, buffers, 0xF000F0);
        float time = KatanaRenderer.time();

        // คลื่นเยอะมากให้ลดรายละเอียด
        int detail = WAVES.size() > 40 ? 16 : WAVES.size() > 12 ? 24 : 40;
        for (WaveFx w : WAVES.values()) {
            Net.WaveMsg m = w.msg;
            float dist = Math.min(m.range(), m.speed() * (w.age + partial));
            float fade = Math.min(1, (m.range() - dist) / (m.speed() * 4) + 0.15f);
            pose.pushPose();
            pose.translate(m.x() + m.dx() * dist - camera.x, m.y() + m.dy() * dist - camera.y,
                    m.z() + m.dz() * dist - camera.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(m.dx(), m.dz())));
            pose.mulPose(Axis.XP.rotation((float) -Math.asin(Math.max(-1, Math.min(1, m.dy())))));
            pose.mulPose(Axis.ZP.rotation(m.roll()));
            float grow = Math.min(1, 0.25f + dist / (m.width() * 0.3f));
            FxGeometry.wave(sink, m.width() * grow, time + m.id() * 3, fade, detail);
            pose.popPose();
        }
        for (Burst b : BURSTS) {
            Net.WaveMsg m = b.msg;
            pose.pushPose();
            pose.translate(m.x() + m.dx() * m.range() - camera.x, m.y() + m.dy() * m.range() - camera.y,
                    m.z() + m.dz() * m.range() - camera.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(m.dx(), m.dz())));
            pose.mulPose(Axis.XP.rotation((float) -Math.asin(Math.max(-1, Math.min(1, m.dy())))));
            pose.mulPose(Axis.ZP.rotation(m.roll()));
            FxGeometry.burst(sink, m.width(), Math.min(1, (b.age + partial) / BURST_TICKS));
            pose.popPose();
        }
        for (AbstractClientPlayer player : mc.level.players()) {
            if (!isDrawing(player)) continue;
            Vec3 p = player.getPosition(partial);
            // มุมมองบุคคลที่หนึ่งของตัวเองไม่ต้องวาดบังจอ
            if (player == mc.player && !Cutscene.active() && mc.options.getCameraType().isFirstPerson()) continue;
            long start = KatanaItem.stateStart(player.getMainHandItem());
            float progress = Math.max(0, Math.min(1, (mc.level.getGameTime() - start + partial) / Config.DRAW_TICKS));
            pose.pushPose();
            pose.translate(p.x - camera.x, p.y + 0.05 - camera.y, p.z - camera.z);
            FxGeometry.aura(sink, time, progress);
            pose.popPose();
        }
        for (Blast b : BLASTS) {
            pose.pushPose();
            pose.translate(b.msg.x() - camera.x, b.msg.y() - camera.y, b.msg.z() - camera.z);
            FxGeometry.explosion(sink, b.msg.radius(), b.age + partial, BLAST_TICKS, b.msg.waveId() * 31L);
            pose.popPose();
        }
        for (Map.Entry<Integer, Anim> e : ANIMS.entrySet()) {
            Entity entity = mc.level.getEntity(e.getKey());
            if (entity == null) continue;
            Anim a = e.getValue();
            Vec3 p = entity.getPosition(partial);
            float t = a.progress();
            pose.pushPose();
            pose.translate(p.x - camera.x, p.y + 1.15 - camera.y, p.z - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(-entity.getViewYRot(partial)));
            if (a.type == 2) {
                for (int side = -1; side <= 1; side += 2) {
                    pose.pushPose();
                    pose.mulPose(Axis.ZP.rotationDegrees(side * 40));
                    FxGeometry.slashArc(sink, 3.2f, t);
                    pose.popPose();
                }
            } else if (a.type == 1) {
                for (int i = 0; i < 6; i++) {
                    pose.pushPose();
                    pose.translate(0, 0, i * 0.6);
                    pose.mulPose(Axis.ZP.rotationDegrees(i * 67));
                    FxGeometry.slashArc(sink, 4f + i * 0.9f, t);
                    pose.popPose();
                }
            } else {
                FxGeometry.slashArc(sink, 3.5f, t);
            }
            pose.popPose();
        }
        for (RenderType type : sink.flush()) buffers.endBatch(type);
    }
}
