package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.TicketMessage;

public interface TicketMessageRepository extends JpaRepository<TicketMessage, Long> {
}
