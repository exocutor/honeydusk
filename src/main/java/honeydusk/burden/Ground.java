package honeydusk.burden;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.SectionPos;

// places for work that no creature and no block of its own carries: particles, blocks that change all the time and dense land
public final class Ground {
    public interface Groups {
        Map<?, ParticleGroup<?>> honeydusk$groups();
    }

    public interface Particles {
        Queue<? extends Particle> honeydusk$particles();
    }

    private static final int CELL = 4;
    // the corners a particle has, what a covered pixel weighs beside them, and how wide one is
    private static final double CORNERS = 4.0, PIXEL = 0.2, WIDE = 0.2;
    // land counts as dense when a section holds so many times the faces of the usual one and at least so many
    private static final double DENSE = 2.5;
    private static final int FACES = 6000;
    // how much of what was seen before is left with each look
    private static final double KEPT = 0.6;

    private static final class Cell {
        final Thing thing;
        double count, x, y, z, low, high, weight, cardWeight;
        int now;

        Cell(Kind kind) { thing = new Thing(kind, Ledger.era); }
    }

    private static final Long2ObjectOpenHashMap<Cell> MOTES = new Long2ObjectOpenHashMap<>(), CHANGED = new Long2ObjectOpenHashMap<>(), LAND = new Long2ObjectOpenHashMap<>();
    private static long looked;

    private Ground() {}

    static void forget() {
        MOTES.clear();
        CHANGED.clear();
        LAND.clear();
        looked = 0L;
    }

    // a section that was built before is built again
    public static void changed(long section) {
        var cell = CHANGED.get(section);
        if (cell == null) CHANGED.put(section, cell = new Cell(Kind.CHANGES));
        cell.now++;
    }

    static void look(ArrayList<Thing> into) {
        long time = System.nanoTime();
        double passed = looked == 0L ? 0.5 : (time - looked) / 1.0e9;
        looked = time;
        particles();
        // particles are told apart from creatures and blocks only in the frames followed thing by thing
        gather(MOTES, Places.figures.processor(Ledger.PARTICLES), Places.figures.card(Ledger.PARTICLES), 0.5, 0.0, into);
        for (var entry : CHANGED.long2ObjectEntrySet()) {
            Cell cell = entry.getValue();
            cell.count = cell.count * KEPT + cell.now / passed * (1.0 - KEPT);
            cell.now = 0;
            cell.weight = cell.count;
            cell.cardWeight = 0.0;
            section(cell.thing, entry.getLongKey());
        }
        gather(CHANGED, Places.figures.account(Ledger.CHANGES), Places.figures.accountCard(Ledger.CHANGES), 0.05, 2.0, into);
        land(into);
    }

    // hands the account over to the cells by their weight, and leaves with it what is not worth a place
    private static void gather(Long2ObjectOpenHashMap<Cell> cells, double processor, double card, double gone, double least, ArrayList<Thing> into) {
        cells.values().removeIf(cell -> cell.count < gone);
        double weight = 0.0, cardWeight = 0.0;
        for (Cell cell : cells.values()) {
            weight += cell.weight;
            cardWeight += cell.cardWeight;
        }
        for (Cell cell : cells.values()) {
            cell.thing.many = (int) Math.round(cell.count);
            cell.thing.given = weight > 0.0 ? processor * cell.weight / weight : 0.0;
            cell.thing.givenCard = cardWeight > 0.0 ? card * cell.cardWeight / cardWeight : 0.0;
            if (cell.count >= least && cell.thing.many > 0) into.add(cell.thing);
        }
    }

    private static void particles() {
        for (Cell cell : MOTES.values()) {
            cell.now = 0;
            cell.weight *= KEPT;
            cell.cardWeight *= KEPT;
        }
        var engine = Minecraft.getInstance().particleEngine;
        for (var group : ((Groups) engine).honeydusk$groups().values()) {
            for (Particle particle : ((Particles) group).honeydusk$particles()) {
                var box = particle.getBoundingBox();
                double x = (box.minX + box.maxX) / 2.0, y = box.minY, z = (box.minZ + box.maxZ) / 2.0;
                long key = SectionPos.asLong(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(y), CELL), Math.floorDiv((int) Math.floor(z), CELL));
                var cell = MOTES.get(key);
                if (cell == null) MOTES.put(key, cell = new Cell(Kind.PARTICLES));
                if (cell.now++ == 0) {
                    cell.x = cell.z = 0.0;
                    cell.low = Double.MAX_VALUE;
                    cell.high = -Double.MAX_VALUE;
                }
                cell.x += x;
                cell.z += z;
                cell.low = Math.min(cell.low, y);
                cell.high = Math.max(cell.high, y);
                cell.weight += 1.0 - KEPT;
                cell.cardWeight += (CORNERS + Eye.covers(x, y, z, WIDE * WIDE) * PIXEL) * (1.0 - KEPT);
            }
        }
        for (Cell cell : MOTES.values()) {
            cell.count = cell.count * KEPT + cell.now * (1.0 - KEPT);
            if (cell.now == 0) continue;
            cell.thing.x = cell.x / cell.now;
            cell.thing.y = cell.low - 0.1;
            cell.thing.z = cell.z / cell.now;
            cell.thing.wide = CELL;
            cell.thing.tall = (float) (cell.high - cell.low + 0.3);
        }
    }

    private static void section(Thing thing, long section) {
        thing.x = SectionPos.sectionToBlockCoord(SectionPos.x(section)) + 8.0;
        thing.y = SectionPos.sectionToBlockCoord(SectionPos.y(section));
        thing.z = SectionPos.sectionToBlockCoord(SectionPos.z(section)) + 8.0;
        thing.wide = thing.tall = 16.0f;
    }

    // sections that hold far more faces than the usual one
    private static void land(ArrayList<Thing> into) {
        for (Cell cell : LAND.values()) cell.now = 0;
        long faces = 0L;
        double covered = 0.0;
        int filled = 0;
        var visible = Minecraft.getInstance().levelRenderer.visibleSections();
        for (int at = 0; at < visible.size(); at++) {
            var section = visible.get(at);
            var mesh = section.getSectionMesh();
            if (!mesh.hasRenderableLayers()) continue;
            int count = 0;
            for (var layer : ChunkSectionLayer.values()) {
                var draw = mesh.getSectionDraw(layer);
                if (draw != null) count += draw.indexCount() / 6;
            }
            if (count == 0) continue;
            faces += count;
            filled++;
            var corner = section.getRenderOrigin();
            double covers = Eye.covers(corner.getX() + 8.0, corner.getY() + 8.0, corner.getZ() + 8.0, 256.0);
            covered += covers;
            var cell = LAND.get(section.getSectionNode());
            if (count < FACES && cell == null) continue;
            if (cell == null) {
                LAND.put(section.getSectionNode(), cell = new Cell(Kind.LAND));
                section(cell.thing, section.getSectionNode());
            }
            cell.now = count;
            cell.cardWeight = covers;
        }
        // near land hides far land, so all of it together paints the picture about once
        double pixel = covered > 0.0 ? PIXEL * Math.min(1.0, Eye.screen() / covered) : 0.0, all = faces * CORNERS + covered * pixel;
        double usual = filled == 0 ? 0.0 : (double) faces / filled, processor = Places.figures.account(Ledger.LAND), card = Places.figures.accountCard(Ledger.LAND);
        var each = LAND.values().iterator();
        while (each.hasNext()) {
            Cell cell = each.next();
            // one that is a place already may fall a little below the measure
            double bar = cell.thing.place == null ? 1.0 : 0.8;
            if (cell.now < FACES * bar || cell.now < usual * DENSE * bar) {
                each.remove();
                continue;
            }
            cell.thing.many = cell.now;
            // sections take the processor alike, whatever they hold
            cell.thing.given = processor / filled;
            cell.thing.givenCard = card * (cell.now * CORNERS + cell.cardWeight * pixel) / all;
            into.add(cell.thing);
        }
    }
}
