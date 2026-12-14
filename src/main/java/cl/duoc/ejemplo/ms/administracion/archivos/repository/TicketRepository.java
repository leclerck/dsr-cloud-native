package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

	Optional<Ticket> findByEventIdAndTicketCode(String eventId, String ticketCode);

	Optional<Ticket> findByStorageKey(String storageKey);

	long countByEventId(String eventId);

	List<Ticket> findByEventId(String eventId);

	@Query("SELECT t.eventId, COUNT(t) FROM Ticket t GROUP BY t.eventId ORDER BY t.eventId")
	List<Object[]> countGroupedByEventId();
}
