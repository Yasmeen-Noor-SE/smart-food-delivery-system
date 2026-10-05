package com.example.smartfooddeliverysystem.model.delivery;

/** Geographic distance calculation shared by delivery policies and driver selection. */
public final class GeoDistance {
    /** Mean Earth radius in kilometers used by the Haversine calculation. */
    private static final double EARTH_RADIUS_KM = 6371;
    /** Prevents instantiation of this stateless utility. */
    private GeoDistance() { }
    /**
     * Calculates straight-line great-circle distance, not road routing distance.
     * @param lat1 origin latitude in degrees
     * @param lon1 origin longitude in degrees
     * @param lat2 destination latitude in degrees
     * @param lon2 destination longitude in degrees
     * @return geographic distance in kilometers
     * @throws IllegalArgumentException when a coordinate is nonfinite or outside its geographic range
     */
    public static double kilometers(double lat1, double lon1, double lat2, double lon2) {
        validateCoordinates(lat1,lon1); validateCoordinates(lat2,lon2);
        double dLat = Math.toRadians(lat2-lat1), dLon = Math.toRadians(lon2-lon1);
        double a = Math.pow(Math.sin(dLat/2),2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))*Math.pow(Math.sin(dLon/2),2);
        a = Math.max(0, Math.min(1, a));
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a),Math.sqrt(1-a));
    }
    /**
     * Checks a latitude/longitude pair before calculation.
     * @param latitude latitude in degrees
     * @param longitude longitude in degrees
     * @throws IllegalArgumentException if either coordinate is invalid
     */
    private static void validateCoordinates(double latitude,double longitude) {
        if (!Double.isFinite(latitude) || Math.abs(latitude)>90 || !Double.isFinite(longitude) || Math.abs(longitude)>180)
            throw new IllegalArgumentException("Invalid geographic coordinates");
    }
}
