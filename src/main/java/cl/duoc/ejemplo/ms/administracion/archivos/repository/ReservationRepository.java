package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.Reservation;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

	List<Reservation> findByEventId(String eventId);

	List<Reservation> findByUser_Id(Long userId);
}
