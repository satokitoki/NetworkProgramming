package common;

import java.util.ArrayList;
import java.util.List;

/**
 * 화살 표적 게임의 화살 궤적 계산. 서버와 클라이언트가 똑같은 코드를 쓴다.
 * 서버는 이 결과로 점수를 판정하고, 클라이언트는 같은 궤적으로 화살 애니메이션을 그린다.
 *
 * 경기장: 가로 W, 세로 H. 왼쪽/오른쪽/위쪽 벽과 장애물(사각형)에 부딪히면 튕긴다. 아래쪽으로 나가면 끝.
 * 화살은 발사대(SHOOTER_X, SHOOTER_Y)에서 각도 angle(도, 0=오른쪽, 90=위쪽)로 날아간다.
 * 가장 먼저 닿은 표적에 맞고, MAX_BOUNCES번까지 튕긴다.
 */
public final class ArrowPhysics {
    private ArrowPhysics() {}

    public static final double W = 1000, H = 640;
    public static final double SHOOTER_X = 500, SHOOTER_Y = 610;
    public static final int MAX_BOUNCES = 3;
    public static final double ARROW_RADIUS = 5;
    private static final double MAX_LENGTH = 4000;

    /** 장애물 (왼쪽 위 x, y, 너비, 높이) */
    public record Box(double x, double y, double w, double h) {
        public String encode() { return (int) x + ":" + (int) y + ":" + (int) w + ":" + (int) h; }

        public static Box decode(String s) {
            String[] p = s.split(":");
            return new Box(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        }
    }

    /** 표적 (번호, 중심, 반지름) */
    public record Target(int id, double x, double y, double r) {
        public String encode() { return id + ":" + (int) x + ":" + (int) y + ":" + (int) r; }

        public static Target decode(String s) {
            String[] p = s.split(":");
            return new Target(Integer.parseInt(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        }
    }

    /** 계산 결과: 지나간 점들(시작점 포함), 맞힌 표적(없으면 null), 튕긴 횟수 */
    public record Shot(List<double[]> points, Target hit, int bounces) {
        /** 점수: 맞히면 1점 + 튕긴 횟수만큼 보너스 */
        public int score() { return hit == null ? 0 : 1 + bounces; }
    }

    /** 각도를 허용 범위(위쪽 반원, 8~172도)로 자른다 */
    public static double clampAngle(double angle) { return Math.max(8, Math.min(172, angle)); }

    public static Shot trace(double angleDeg, List<Box> boxes, List<Target> targets) {
        double a = Math.toRadians(clampAngle(angleDeg));
        double x = SHOOTER_X, y = SHOOTER_Y;
        double dx = Math.cos(a), dy = -Math.sin(a);       // 화면 좌표는 아래로 갈수록 y가 크다
        List<double[]> points = new ArrayList<>();
        points.add(new double[]{x, y});
        double travelled = 0;
        int bounces = 0;

        while (travelled < MAX_LENGTH) {
            // 1) 다음 벽/장애물까지의 거리
            double tWall = Double.MAX_VALUE;
            int axis = -1;                                  // 0: 좌우로 튕김(dx 반전), 1: 위아래로 튕김(dy 반전), 2: 바닥으로 나감
            if (dx < 0) { double t = (ARROW_RADIUS - x) / dx; if (t < tWall) { tWall = t; axis = 0; } }
            if (dx > 0) { double t = (W - ARROW_RADIUS - x) / dx; if (t < tWall) { tWall = t; axis = 0; } }
            if (dy < 0) { double t = (ARROW_RADIUS - y) / dy; if (t < tWall) { tWall = t; axis = 1; } }
            if (dy > 0) { double t = (H - y) / dy; if (t < tWall) { tWall = t; axis = 2; } }
            for (Box b : boxes) {
                double[] hit = rayBox(x, y, dx, dy, b);
                if (hit != null && hit[0] > 1e-6 && hit[0] < tWall) { tWall = hit[0]; axis = (int) hit[1]; }
            }

            // 2) 그 전에 표적에 닿는지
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

    /** 반직선이 원에 처음 닿는 거리 (없으면 -1) */
    private static double rayCircle(double x, double y, double dx, double dy, double cx, double cy, double r) {
        double fx = x - cx, fy = y - cy;
        double b = fx * dx + fy * dy;
        double c = fx * fx + fy * fy - r * r;
        double disc = b * b - c;
        if (disc < 0) return -1;
        double t = -b - Math.sqrt(disc);
        return t >= 0 ? t : -1;
    }

    /** 반직선이 (화살 두께만큼 키운) 사각형에 처음 닿는 거리와 튕기는 방향. 없으면 null. */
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
