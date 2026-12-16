package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.Reservation;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

	List<Reservation> findByEventId(String eventId);

	List<Reservation> findByUser_Id(Long userId);

	/**
	 * Rows: [eventId, reservationId, userId, createdAt, ticketCount].
	 * LEFT JOIN keeps reservations without tickets (count 0).
	 */
	@Query("""
			SELECT r.eventId, r.id, u.userId, r.createdAt, COUNT(t)
			FROM Reservation r JOIN r.user u LEFT JOIN r.tickets t
			WHERE r.eventId = :eventId
			GROUP BY r.eventId, r.id, u.userId, r.createdAt
			ORDER BY r.id""")
	List<Object[]> findReservationStatsByEventId(@Param("eventId") String eventId);

	/**
	 * Same row shape as {@link #findReservationStatsByEventId(String)} for all events.
	 */
	@Query("""
			SELECT r.eventId, r.id, u.userId, r.createdAt, COUNT(t)
			FROM Reservation r JOIN r.user u LEFT JOIN r.tickets t
			GROUP BY r.eventId, r.id, u.userId, r.createdAt
			ORDER BY r.eventId, r.id""")
	List<Object[]> findAllReservationStats();
}
