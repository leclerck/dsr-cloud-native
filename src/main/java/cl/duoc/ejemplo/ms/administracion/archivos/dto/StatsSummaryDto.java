package cl.duoc.ejemplo.ms.administracion.archivos.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StatsSummaryDto {

	private long totalEvents;
	private long totalReservations;
	private long totalTickets;
	private List<EventStatsDto> events;
}
