package com.garagedesk.appointment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /** Appointments whose interval [startsAt, endsAt) intersects [from, to). */
    @Query("""
            select count(a) from Appointment a
            where a.startsAt < :to and a.endsAt > :from and a.status in :statuses
            """)
    long countOverlapping(@Param("from") Instant from, @Param("to") Instant to,
                          @Param("statuses") Collection<AppointmentStatus> statuses);

    @Query("""
            select count(a) from Appointment a
            where a.vehicle.id = :vehicleId and a.startsAt < :to and a.endsAt > :from and a.status in :statuses
            """)
    long countOverlappingForVehicle(@Param("vehicleId") long vehicleId, @Param("from") Instant from,
                                    @Param("to") Instant to,
                                    @Param("statuses") Collection<AppointmentStatus> statuses);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.owner"})
    List<Appointment> findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAt(Instant from, Instant to);

    long countByStatus(AppointmentStatus status);
}
