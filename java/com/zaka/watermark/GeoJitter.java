package com.zaka.watermark;

import java.util.Random;

/** 经纬度微幅随机偏移：在指定半径（米）内随机取一个点 */
public final class GeoJitter {

    /** 每度纬度约等于的米数 */
    private static final double METERS_PER_DEG_LAT = 111320.0;

    private GeoJitter() {
    }

    /**
     * 在 lat/lon 周围 radiusMeters 米范围内随机偏移。
     * 半径按面积均匀分布（不会都挤在圆心），半径 0 时原样返回。
     *
     * @return {lat, lon}
     */
    public static double[] offset(double lat, double lon, int radiusMeters, Random r) {
        if (radiusMeters <= 0 || Double.isNaN(lat) || Double.isNaN(lon)) {
            return new double[]{lat, lon};
        }
        Random rnd = r != null ? r : new Random();
        double radius = radiusMeters * Math.sqrt(rnd.nextDouble());
        double angle = rnd.nextDouble() * Math.PI * 2.0;
        double dNorth = radius * Math.cos(angle);
        double dEast = radius * Math.sin(angle);

        double newLat = lat + dNorth / METERS_PER_DEG_LAT;
        double cos = Math.cos(Math.toRadians(lat));
        if (Math.abs(cos) < 1e-6) {
            cos = cos < 0 ? -1e-6 : 1e-6;
        }
        double newLon = lon + dEast / (METERS_PER_DEG_LAT * cos);

        if (newLat > 90.0) {
            newLat = 90.0;
        } else if (newLat < -90.0) {
            newLat = -90.0;
        }
        newLon = ((newLon + 540.0) % 360.0) - 180.0;
        return new double[]{newLat, newLon};
    }

    /** 两点间地表距离（米），用等距圆柱近似，几十米尺度足够准 */
    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double midLat = Math.toRadians((lat1 + lat2) / 2.0);
        double dy = (lat2 - lat1) * METERS_PER_DEG_LAT;
        double dx = (lon2 - lon1) * METERS_PER_DEG_LAT * Math.cos(midLat);
        return Math.sqrt(dx * dx + dy * dy);
    }
}
