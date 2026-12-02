package common;

import java.util.ArrayList;
import java.util.List;

public final class ArrowPhysics {
    private ArrowPhysics() {}

    public static final double W = 1000, H = 640;
    public static final double SHOOTER_X = 500, SHOOTER_Y = 610;
    public static final int MAX_BOUNCES = 3;
    public static final double ARROW_RADIUS = 5;
    private static final double MAX_LENGTH = 4000;

    public record Box(double x, double y, double w, double h) {
        public String encode() { return (int) x + ":" + (int) y + ":" + (int) w + ":" + (int) h; }

        public static Box decode(String s) {
            String[] p = s.split(":");
            return new Box(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        }
    }

    public record Target(int id, double x, double y, double r) {
        public String encode() { return id + ":" + (int) x + ":" + (int) y + ":" + (int) r; }

        public static Target decode(String s) {
            String[] p = s.split(":");
            return new Target(Integer.parseInt(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        }
    }

    public record Shot(List<double[]> points, Target hit, int bounces) {

        public int score() { return hit == null ? 0 : 1 + bounces; }
    }

    public static double clampAngle(double angle) { return Math.max(8, Math.min(172, angle)); }

    public static Shot trace(double angleDeg, List<Box> boxes, List<Target> targets) {
        double a = Math.toRadians(clampAngle(angleDeg));
        double x = SHOOTER_X, y = SHOOTER_Y;
        double dx = Math.cos(a), dy = -Math.sin(a);
        List<double[]> points = new ArrayList<>();
        points.add(new double[]{x, y});
        double travelled = 0;
        int bounces = 0;

        while (travelled < MAX_LENGTH) {

            double tWall = Double.MAX_VALUE;
            int axis = -1;
            if (dx < 0) { double t = (ARROW_RADIUS - x) / dx; if (t < tWall) { tWall = t; axis = 0; } }
            if (dx > 0) { double t = (W - ARROW_RADIUS - x) / dx; if (t < tWall) { tWall = t; axis = 0; } }
            if (dy < 0) { double t = (ARROW_RADIUS - y) / dy; if (t < tWall) { tWall = t; axis = 1; } }
            if (dy > 0) { double t = (H - y) / dy; if (t < tWall) { tWall = t; axis = 2; } }
            for (Box b : boxes) {
                double[] hit = rayBox(x, y, dx, dy, b);
                if (hit != null && hit[0] > 1e-6 && hit[0] < tWall) { tWall = hit[0]; axis = (int) hit[1]; }
            }

            Target first = null;
            double tTarget = tWall;
            for (Target tg : targets) {
                double t = rayCircle(x, y, dx, dy, tg.x(), tg.y(), tg.r() + ARROW_RADIUS);
                if (t >= 0 && t < tTarget) { tTarget = t; first = tg; }
            }
            if (first != null) {
                points.add(new double[]{x + dx * tTarget, y + dy * tTarget});
                return new Shot(points, first, bounces);
            }

            x += dx * tWall;
            y += dy * tWall;
            travelled += tWall;
            points.add(new double[]{x, y});
            if (axis == 2 || bounces == MAX_BOUNCES) break;
            if (axis == 0) dx = -dx; else dy = -dy;
            bounces++;
        }
        return new Shot(points, null, bounces);
    }

    private static double rayCircle(double x, double y, double dx, double dy, double cx, double cy, double r) {
        double fx = x - cx, fy = y - cy;
        double b = fx * dx + fy * dy;
        double c = fx * fx + fy * fy - r * r;
        double disc = b * b - c;
        if (disc < 0) return -1;
        double t = -b - Math.sqrt(disc);
        return t >= 0 ? t : -1;
    }

    private static double[] rayBox(double x, double y, double dx, double dy, Box b) {
        double minX = b.x() - ARROW_RADIUS, maxX = b.x() + b.w() + ARROW_RADIUS;
        double minY = b.y() - ARROW_RADIUS, maxY = b.y() + b.h() + ARROW_RADIUS;
        double tx1 = dx != 0 ? (minX - x) / dx : Double.NEGATIVE_INFINITY;
        double tx2 = dx != 0 ? (maxX - x) / dx : Double.POSITIVE_INFINITY;
        double ty1 = dy != 0 ? (minY - y) / dy : Double.NEGATIVE_INFINITY;
        double ty2 = dy != 0 ? (maxY - y) / dy : Double.POSITIVE_INFINITY;
        if (dx == 0 && (x < minX || x > maxX)) return null;
        if (dy == 0 && (y < minY || y > maxY)) return null;
        double tEnterX = Math.min(tx1, tx2), tExitX = Math.max(tx1, tx2);
        double tEnterY = Math.min(ty1, ty2), tExitY = Math.max(ty1, ty2);
        double tEnter = Math.max(tEnterX, tEnterY), tExit = Math.min(tExitX, tExitY);
        if (tEnter > tExit || tExit < 0 || tEnter < 0) return null;
        return new double[]{tEnter, tEnterX > tEnterY ? 0 : 1};
    }
}
