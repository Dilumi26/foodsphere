package com.foodsphere.user.account;

/**
 * The {@code driverProfile} part of {@link UserSummary}. The plate and licence number are null
 * for a bicycle rider who has none.
 */
public record DriverDetails(VehicleType vehicleType, String licencePlate, String licenceNumber) {

    public static DriverDetails from(DriverProfile profile) {
        return new DriverDetails(profile.getVehicleType(), profile.getLicencePlate(),
                profile.getLicenceNumber());
    }
}
