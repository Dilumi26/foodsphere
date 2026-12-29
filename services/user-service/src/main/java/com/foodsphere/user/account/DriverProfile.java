package com.foodsphere.user.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** A driver's vehicle details (table {@code driver_profiles}, agreement §3). One per driver. */
@Entity
@Table(name = "driver_profiles")
public class DriverProfile {

    /** The driver's user id is also this row's id, so it is not generated. */
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 20)
    private VehicleType vehicleType;

    /** Empty only for a bicycle (V2 check constraint). */
    @Column(name = "licence_plate", unique = true, length = 15)
    private String licencePlate;

    /** Empty only for a bicycle (V2 check constraint). */
    @Column(name = "licence_number", unique = true, length = 20)
    private String licenceNumber;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DriverProfile() {
        // for JPA
    }

    public DriverProfile(UUID userId, VehicleType vehicleType, String licencePlate, String licenceNumber) {
        this.userId = userId;
        this.vehicleType = vehicleType;
        this.licencePlate = licencePlate;
        this.licenceNumber = licenceNumber;
    }

    public UUID getUserId() {
        return userId;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public String getLicencePlate() {
        return licencePlate;
    }

    public String getLicenceNumber() {
        return licenceNumber;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
