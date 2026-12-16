package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

	Optional<Ticket> findByEventIdAndTicketCode(String eventId, String ticketCode);

	Optional<Ticket> findByStorageKey(String storageKey);

	List<Ticket> findByEventId(String eventId);
}
