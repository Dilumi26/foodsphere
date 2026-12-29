-- V2: a bicycle has no number plate and needs no driving licence, so both may be empty
-- for bicycles only (issue #37, agreement §3 driver_profiles).
-- UNIQUE still holds for the values that are filled in: PostgreSQL never treats two NULLs as equal.

ALTER TABLE driver_profiles
    ALTER COLUMN licence_plate  DROP NOT NULL,
    ALTER COLUMN licence_number DROP NOT NULL,
    ADD CONSTRAINT driver_profiles_licence_required
        CHECK (vehicle_type = 'BICYCLE'
               OR (licence_plate IS NOT NULL AND licence_number IS NOT NULL));
