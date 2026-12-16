package cl.duoc.ejemplo.ms.administracion.archivos.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.EventStatsDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.StatsSummaryDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketRequestDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketResponseDto;
import cl.duoc.ejemplo.ms.administracion.archivos.service.TicketService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/tickets")
@RequiredArgsConstructor
public class TicketController {

	private final TicketService ticketService;

	/**
	 * Genera y almacena uno o más tickets (quantity, default 1).
	 * Persiste usuario, reserva y tickets en Oracle; PDF en S3/EFS bajo
	 * {eventId}/{sanitizedUserName}/{ticketId}.pdf
	 */
	@PostMapping
	public ResponseEntity<List<TicketResponseDto>> generateTicket(@RequestBody TicketRequestDto request) {

		List<TicketResponseDto> response = ticketService.generateAndStore(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	/**
	 * Sube un PDF existente. userName se usa (sanitizado) en la ruta S3/EFS.
	 */
	@PostMapping("/upload")
	public ResponseEntity<TicketResponseDto> uploadTicket(@RequestParam String eventId, @RequestParam String userId,
			@RequestParam String userName, @RequestParam String userEmail, @RequestParam String ticketId,
			@RequestParam("file") MultipartFile file) {

		TicketResponseDto response = ticketService.uploadPdf(eventId, userId, userName, userEmail, ticketId, file);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	/**
	 * Descarga un ticket. El segmento userName se sanitiza igual que al guardar
	 * (espacios/acentos → guiones bajos).
	 */
	@GetMapping("/{eventId}/{userName}/{ticketId}")
	public ResponseEntity<byte[]> downloadTicket(@PathVariable String eventId, @PathVariable String userName,
			@PathVariable String ticketId) {

		byte[] pdf = ticketService.downloadTicket(eventId, userName, ticketId);
		String filename = ticketId.endsWith(".pdf") ? ticketId : ticketId + ".pdf";

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
				.contentType(MediaType.APPLICATION_PDF).body(pdf);
	}

	@GetMapping("/event/{eventId}")
	public ResponseEntity<byte[]> downloadByEvent(@PathVariable String eventId) {

		byte[] zip = ticketService.downloadByEvent(eventId);

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + eventId + "-tickets.zip\"")
				.contentType(MediaType.parseMediaType("application/zip")).body(zip);
	}

	/**
	 * ZIP de tickets de un usuario en un evento. userName se sanitiza como en S3.
	 */
	@GetMapping("/event/{eventId}/user/{userName}")
	public ResponseEntity<byte[]> downloadByUser(@PathVariable String eventId, @PathVariable String userName) {

		byte[] zip = ticketService.downloadByUser(eventId, userName);
		String sanitized = ticketService.sanitizePathSegment(userName);

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"" + eventId + "-" + sanitized + "-tickets.zip\"")
				.contentType(MediaType.parseMediaType("application/zip")).body(zip);
	}

	@PutMapping
	public ResponseEntity<TicketResponseDto> updateTicket(@RequestBody TicketRequestDto request) {

		TicketResponseDto response = ticketService.updateTicket(request);
		return ResponseEntity.ok(response);
	}

	/**
	 * Elimina el ticket de S3/EFS y Oracle. La reserva y el usuario se conservan.
	 */
	@DeleteMapping("/{eventId}/{userName}/{ticketId}")
	public ResponseEntity<Void> deleteTicket(@PathVariable String eventId, @PathVariable String userName,
			@PathVariable String ticketId) {

		ticketService.deleteTicket(eventId, userName, ticketId);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/stats")
	public ResponseEntity<StatsSummaryDto> statsByEvent() {
		return ResponseEntity.ok(ticketService.statsByEvent());
	}

	@GetMapping("/stats/{eventId}")
	public ResponseEntity<EventStatsDto> statsForEvent(@PathVariable String eventId) {
		return ResponseEntity.ok(ticketService.statsForEvent(eventId));
	}
}
