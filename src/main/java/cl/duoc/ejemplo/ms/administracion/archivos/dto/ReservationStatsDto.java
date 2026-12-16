package cl.duoc.ejemplo.ms.administracion.archivos.dto;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReservationStatsDto {

	private Long reservationId;
	private String userId;
	private Instant createdAt;
	private long ticketCount;
}
