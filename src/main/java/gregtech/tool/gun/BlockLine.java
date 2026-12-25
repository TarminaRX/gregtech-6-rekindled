package gregtech.tool.gun;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Every block that a straight line passes through, in order. The original's {@code WD.line}, step by step. */
final class BlockLine {
    /** Just to prevent accidental endless loops. */
    private static final int MAX_STEPS = 2000;
    private static final double FAR = 999;

    private BlockLine() {}

    static List<BlockPos> between(Vec3 start, Vec3 end) {
        List<BlockPos> line = new ArrayList<>();
        if (Double.isNaN(start.x) || Double.isNaN(start.y) || Double.isNaN(start.z) || Double.isNaN(end.x) || Double.isNaN(end.y) || Double.isNaN(end.z)) return line;
        double x = start.x;
        double y = start.y;
        double z = start.z;
        int sx = floor(x);
        int sy = floor(y);
        int sz = floor(z);
        int ex = floor(end.x);
        int ey = floor(end.y);
        int ez = floor(end.z);
        line.add(new BlockPos(sx, sy, sz));
        for (int attempt = MAX_STEPS; attempt-- >= 0; ) {
            if (Double.isNaN(x) || Double.isNaN(y) || Double.isNaN(z)) return line;
            if (sx == ex && sy == ey && sz == ez) return line;
            double nx = FAR;
            double ny = FAR;
            double nz = FAR;
            double ndx = FAR;
            double ndy = FAR;
            double ndz = FAR;
            double distX = end.x - x;
            double distY = end.y - y;
            double distZ = end.z - z;
            if (ex != sx) nx = ex > sx ? sx + 1 : sx;
            if (ey != sy) ny = ey > sy ? sy + 1 : sy;
            if (ez != sz) nz = ez > sz ? sz + 1 : sz;
            if (ex != sx) ndx = (nx - x) / distX;
            if (ey != sy) ndy = (ny - y) / distY;
            if (ez != sz) ndz = (nz - z) / distZ;
            boolean backX = false;
            boolean backY = false;
            boolean backZ = false;
            if (ndx < ndy && ndx < ndz) {
                backX = ex <= sx;
                x = nx;
                y += distY * ndx;
                z += distZ * ndx;
            } else if (ndy < ndz) {
                backY = ey <= sy;
                x += distX * ndy;
                y = ny;
                z += distZ * ndy;
            } else {
                backZ = ez <= sz;
                x += distX * ndz;
                y += distY * ndz;
                z = nz;
            }
            sx = floor(x) - (backX ? 1 : 0);
            sy = floor(y) - (backY ? 1 : 0);
            sz = floor(z) - (backZ ? 1 : 0);
            line.add(new BlockPos(sx, sy, sz));
        }
        return line;
    }

    /** The original truncates towards zero and then corrects, which is the same as rounding down. */
    private static int floor(double value) {
        int rounded = (int) value;
        return rounded > value ? rounded - 1 : rounded;
    }
}
