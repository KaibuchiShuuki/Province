package com.mcprovince.core;

import java.util.*;

/**
 * JDK-8386576 can close a single Area as many horizontal strips. A cut has
 * two opposite directed edges on the same row. Cancel only their common
 * interval. A real shoreline, a hole or a gap has no opposing edge.
 * The input is the flattened path from Area, never arbitrary user polygons.
 */
final class ContourJoiner {
    private ContourJoiner() {}

    private record Point(double x, double z) {
        Point { if (x == 0) x = 0; if (z == 0) z = 0; } // normalize negative zero
    }
    private record Edge(Point start, Point end) {}
    private record Event(double x, int delta) {}

    static List<double[]> join(List<double[]> raw) {
        if (raw.size() < 2) return raw;
        // Only rows used by more than one path can have a cut.
        Map<Double, double[]> seen = new HashMap<>();
        Set<Double> candidates = new HashSet<>();
        for (double[] ring : raw) {
            for (int a = ring.length - 2, b = 0; b < ring.length; a = b, b += 2) {
                double z = ring[b + 1] + 0.0;
                if (ring[a + 1] != z || ring[a] == ring[b]) continue;
                double[] prev = seen.putIfAbsent(z, ring);
                if (prev != null && prev != ring) candidates.add(z);
            }
        }
        if (candidates.isEmpty()) return raw;
        Map<Double, Double> lengths = new HashMap<>();
        Map<Double, List<Event>> rows = new HashMap<>();
        for (double[] ring : raw) {
            for (int a = ring.length - 2, b = 0; b < ring.length; a = b, b += 2) {
                double z = ring[b + 1] + 0.0;
                if (ring[a + 1] != z || ring[a] == ring[b] || !candidates.contains(z)) continue;
                List<Event> row = rows.computeIfAbsent(z, k -> new ArrayList<>());
                lengths.merge(z, Math.abs(ring[b] - ring[a]), Double::sum);
                row.add(new Event(ring[a], 1));
                row.add(new Event(ring[b], -1));
            }
        }
        Map<Point, List<Edge>> outgoing = new LinkedHashMap<>();
        for (var entry : rows.entrySet()) {
            double z = entry.getKey();
            List<Event> events = entry.getValue();
            events.sort(Comparator.comparingDouble(Event::x));
            int balance = 0;
            double prev = events.get(0).x;
            double remaining = 0;
            List<Edge> keep = new ArrayList<>();
            for (Event event : events) {
                if (balance != 0 && prev != event.x) {
                    Point p = new Point(prev, z), q = new Point(event.x, z);
                    keep.add(balance > 0 ? new Edge(p, q) : new Edge(q, p));
                    remaining += event.x - prev;
                }
                balance += event.delta;
                prev = event.x;
            }
            if (remaining >= lengths.get(z)) candidates.remove(z);
            else for (Edge e : keep) add(outgoing, e);
        }
        if (candidates.isEmpty()) return raw;
        for (double[] ring : raw) {
            Point p = new Point(ring[ring.length - 2], ring[ring.length - 1]);
            for (int b = 0; b < ring.length; b += 2) {
                Point q = new Point(ring[b], ring[b + 1]);
                if (!p.equals(q) && !(p.z == q.z && candidates.contains(p.z))) add(outgoing, new Edge(p, q));
                p = q;
            }
        }
        List<double[]> result = new ArrayList<>();
        while (!outgoing.isEmpty()) {
            Point start = outgoing.keySet().iterator().next(), current = start;
            Edge incoming = null;
            double[] points = new double[32];
            int count = 0;
            do {
                List<Edge> options = outgoing.get(current);
                if (options == null) return raw; // never emit a partial outline
                Edge next = choose(options, incoming);
                options.remove(next);
                if (options.isEmpty()) outgoing.remove(current);
                if (count == points.length) points = Arrays.copyOf(points, count * 2);
                points[count++] = current.x;
                points[count++] = current.z;
                incoming = next;
                current = next.end;
            } while (!current.equals(start));
            if (count >= 6) result.add(Arrays.copyOf(points, count));
        }
        return result.isEmpty() ? raw : result;
    }

    private static void add(Map<Point, List<Edge>> graph, Edge edge) {
        graph.computeIfAbsent(edge.start, key -> new ArrayList<>(1)).add(edge);
    }

    // Area traverses outer contours clockwise in Cartesian coordinates.
    // At a corner shared by two islands take the clockwise turn.
    private static Edge choose(List<Edge> options, Edge in) {
        if (options.size() == 1 || in == null) return options.get(0);
        double dx = in.end.x - in.start.x, dz = in.end.z - in.start.z;
        Edge best = null;
        double angle = Double.POSITIVE_INFINITY;
        for (Edge e : options) {
            double x = e.end.x - e.start.x, z = e.end.z - e.start.z;
            double turn = Math.atan2(dx * z - dz * x, dx * x + dz * z);
            if (turn < angle) { best = e; angle = turn; }
        }
        return best;
    }

    static double signedArea(double[] p) {
        double sum = 0;
        for (int a = p.length - 2, b = 0; b < p.length; a = b, b += 2) {
            sum += (p[a] - p[0]) * (p[b + 1] - p[1]) - (p[b] - p[0]) * (p[a + 1] - p[1]);
        }
        return sum * 0.5;
    }
}
