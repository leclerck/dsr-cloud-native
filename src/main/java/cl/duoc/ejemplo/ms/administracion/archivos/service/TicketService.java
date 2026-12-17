package cl.duoc.ejemplo.ms.administracion.archivos.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.EventStatsDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.ReservationStatsDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.S3ObjectDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.StatsSummaryDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketRequestDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketResponseDto;
import cl.duoc.ejemplo.ms.administracion.archivos.entity.AppUser;
import cl.duoc.ejemplo.ms.administracion.archivos.entity.Reservation;
import cl.duoc.ejemplo.ms.administracion.archivos.entity.Ticket;
import cl.duoc.ejemplo.ms.administracion.archivos.exception.InvalidFileException;
import cl.duoc.ejemplo.ms.administracion.archivos.exception.InvalidTicketException;
import cl.duoc.ejemplo.ms.administracion.archivos.exception.S3UploadException;
import cl.duoc.ejemplo.ms.administracion.archivos.messaging.producer.TicketCreatedEvent;
import cl.duoc.ejemplo.ms.administracion.archivos.repository.AppUserRepository;
import cl.duoc.ejemplo.ms.administracion.archivos.repository.ReservationRepository;
import cl.duoc.ejemplo.ms.administracion.archivos.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

	private static final String PDF_CONTENT_TYPE = "application/pdf";

	private final PdfTicketService pdfTicketService;
	private final EfsService efsService;
	private final AwsS3Service awsS3Service;
	private final AppUserRepository appUserRepository;
	private final ReservationRepository reservationRepository;
	private final TicketRepository ticketRepository;
	private final ApplicationEventPublisher eventPublisher;

	@Value("${aws.s3.bucket}")
	private String bucket;

	/**
	 * Sanitizes a display name for use as an S3/EFS path segment:
	 * strips accents, replaces non-alphanumeric characters with underscores,
	 * collapses repeats, and trims leading/trailing underscores.
	 */
	public String sanitizePathSegment(String name) {
		if (name == null || name.isBlank()) {
			return "unknown";
		}
		String normalized = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
				.replaceAll("\\p{M}+", "");
		String replaced = normalized.replaceAll("[^A-Za-z0-9]+", "_");
		String sanitized = replaced.replaceAll("_+", "_").replaceAll("^_|_$", "");
		return sanitized.isEmpty() ? "unknown" : sanitized;
	}

	public String buildKey(String eventId, String userName, String ticketId) {
		String sanitizedName = sanitizePathSegment(userName);
		String normalizedTicketId = ticketId.endsWith(".pdf") ? ticketId : ticketId + ".pdf";
		return eventId + "/" + sanitizedName + "/" + normalizedTicketId;
	}

	@Transactional
	public List<TicketResponseDto> generateAndStore(TicketRequestDto request) {

		validateTicketRequest(request);
		int quantity = resolveQuantity(request.getQuantity());

		AppUser user = upsertUser(request.getUserId(), request.getUserName(), request.getUserEmail());
		Reservation reservation = createReservation(user, request.getEventId());

		List<TicketResponseDto> responses = new ArrayList<>(quantity);
		for (int i = 1; i <= quantity; i++) {
			String ticketCode = quantity == 1 ? request.getTicketId() : buildTicketCode(request.getTicketId(), i);
			TicketRequestDto ticketRequest = copyWithTicketId(request, ticketCode);

			String key = buildKey(ticketRequest.getEventId(), ticketRequest.getUserName(), ticketCode);
			byte[] pdfBytes = pdfTicketService.generateTicketPdf(ticketRequest);
			dualWrite(key, pdfBytes);

			Ticket ticket = persistTicket(reservation, ticketRequest, key);
			TicketResponseDto response = toResponse(key, ticketRequest, reservation.getId(), ticket.getTicketCode());
			responses.add(response);
			eventPublisher.publishEvent(new TicketCreatedEvent(response));
		}

		return responses;
	}

	@Transactional
	public TicketResponseDto uploadPdf(String eventId, String userId, String userName, String userEmail,
			String ticketId, MultipartFile file) {

		if (isBlank(eventId) || isBlank(userId) || isBlank(userName) || isBlank(userEmail) || isBlank(ticketId)) {
			throw new InvalidTicketException("eventId, userId, userName, userEmail y ticketId son obligatorios");
		}

		if (file == null || file.isEmpty()) {
			throw new InvalidFileException("El archivo PDF está vacío o es nulo");
		}

		AppUser user = upsertUser(userId, userName, userEmail);
		Reservation reservation = createReservation(user, eventId);

		String key = buildKey(eventId, userName, ticketId);

		try {
			byte[] content = file.getBytes();
			String contentType = file.getContentType() != null ? file.getContentType() : PDF_CONTENT_TYPE;

			efsService.saveBytes(key, content);
			awsS3Service.uploadBytes(bucket, key, content, contentType);
		} catch (IOException e) {
			throw new S3UploadException("Error al guardar el ticket en EFS: " + e.getMessage(), e);
		}

		TicketRequestDto meta = new TicketRequestDto();
		meta.setEventId(eventId);
		meta.setUserId(userId);
		meta.setUserName(userName);
		meta.setUserEmail(userEmail);
		meta.setTicketId(ticketId);

		persistTicket(reservation, meta, key);

		return TicketResponseDto.builder().eventId(eventId).userId(userId).userName(userName).userEmail(userEmail)
				.ticketId(ticketId).reservationId(reservation.getId()).s3Key(key).bucket(bucket).build();
	}

	public byte[] downloadTicket(String eventId, String userName, String ticketId) {
		String key = buildKey(eventId, userName, ticketId);
		return awsS3Service.downloadAsBytes(bucket, key);
	}

	public byte[] downloadByEvent(String eventId) {
		return zipObjects(eventId + "/");
	}

	public byte[] downloadByUser(String eventId, String userName) {
		String sanitized = sanitizePathSegment(userName);
		return zipObjects(eventId + "/" + sanitized + "/");
	}

	@Transactional
	public TicketResponseDto updateTicket(TicketRequestDto request) {

		validateTicketRequest(request);

		AppUser user = upsertUser(request.getUserId(), request.getUserName(), request.getUserEmail());

		String key = buildKey(request.getEventId(), request.getUserName(), request.getTicketId());
		byte[] pdfBytes = pdfTicketService.generateTicketPdf(request);
		dualWrite(key, pdfBytes);

		Ticket ticket = ticketRepository.findByEventIdAndTicketCode(request.getEventId(), request.getTicketId())
				.orElse(null);

		Long reservationId;
		if (ticket != null) {
			ticket.setEventName(request.getEventName());
			ticket.setEventDate(request.getEventDate());
			ticket.setVenue(request.getVenue());
			ticket.setZone(request.getZone());
			ticket.setPrice(request.getPrice());
			ticket.setStorageKey(key);
			ticketRepository.save(ticket);
			reservationId = ticket.getReservation().getId();
		} else {
			Reservation reservation = createReservation(user, request.getEventId());
			persistTicket(reservation, request, key);
			reservationId = reservation.getId();
		}

		return toResponse(key, request, reservationId, request.getTicketId());
	}

	@Transactional
	public void deleteTicket(String eventId, String userName, String ticketId) {

		String key = buildKey(eventId, userName, ticketId);
		awsS3Service.deleteObject(bucket, key);

		try {
			efsService.delete(key);
		} catch (IOException e) {
			log.warn("No se pudo eliminar el ticket de EFS ({}): {}", key, e.getMessage());
		}

		ticketRepository.findByStorageKey(key)
				.or(() -> ticketRepository.findByEventIdAndTicketCode(eventId, normalizeTicketCode(ticketId)))
				.ifPresent(ticketRepository::delete);
	}

	@Transactional(readOnly = true)
	public StatsSummaryDto statsByEvent() {
		List<Object[]> rows = reservationRepository.findAllReservationStats();

		Map<String, List<ReservationStatsDto>> byEvent = new LinkedHashMap<>();
		for (Object[] row : rows) {
			String eventId = (String) row[0];
			byEvent.computeIfAbsent(eventId, k -> new ArrayList<>()).add(toReservationStats(row));
		}

		List<EventStatsDto> events = new ArrayList<>(byEvent.size());
		byEvent.forEach((eventId, reservations) -> events.add(toEventStats(eventId, reservations)));

		long totalReservations = events.stream().mapToLong(EventStatsDto::getTotalReservations).sum();
		long totalTickets = events.stream().mapToLong(EventStatsDto::getTotalTickets).sum();

		return new StatsSummaryDto(events.size(), totalReservations, totalTickets, events);
	}

	@Transactional(readOnly = true)
	public EventStatsDto statsForEvent(String eventId) {
		List<ReservationStatsDto> reservations = reservationRepository.findReservationStatsByEventId(eventId).stream()
				.map(this::toReservationStats).toList();
		return toEventStats(eventId, reservations);
	}

	private ReservationStatsDto toReservationStats(Object[] row) {
		return new ReservationStatsDto(((Number) row[1]).longValue(), (String) row[2], (Instant) row[3],
				((Number) row[4]).longValue());
	}

	private EventStatsDto toEventStats(String eventId, List<ReservationStatsDto> reservations) {
		long totalTickets = reservations.stream().mapToLong(ReservationStatsDto::getTicketCount).sum();
		return new EventStatsDto(eventId, reservations.size(), totalTickets, reservations);
	}

	private AppUser upsertUser(String userId, String userName, String userEmail) {
		return appUserRepository.findByEmail(userEmail).map(existing -> {
			existing.setName(userName);
			if (!isBlank(userId)) {
				existing.setUserId(userId);
			}
			return appUserRepository.save(existing);
		}).orElseGet(() -> appUserRepository.save(AppUser.builder().userId(userId).name(userName).email(userEmail)
				.build()));
	}

	private Reservation createReservation(AppUser user, String eventId) {
		return reservationRepository.save(Reservation.builder().user(user).eventId(eventId).build());
	}

	private Ticket persistTicket(Reservation reservation, TicketRequestDto request, String storageKey) {
		Ticket ticket = Ticket.builder().reservation(reservation).ticketCode(normalizeTicketCode(request.getTicketId()))
				.eventId(request.getEventId()).eventName(request.getEventName()).eventDate(request.getEventDate())
				.venue(request.getVenue()).zone(request.getZone()).price(request.getPrice()).storageKey(storageKey)
				.build();
		return ticketRepository.save(ticket);
	}

	private void dualWrite(String key, byte[] pdfBytes) {
		try {
			efsService.saveBytes(key, pdfBytes);
			awsS3Service.uploadBytes(bucket, key, pdfBytes, PDF_CONTENT_TYPE);
		} catch (IOException e) {
			throw new S3UploadException("Error al guardar el ticket en EFS: " + e.getMessage(), e);
		}
	}

	private byte[] zipObjects(String prefix) {

		List<S3ObjectDto> objects = awsS3Service.listObjectsByPrefix(bucket, prefix);
		List<S3ObjectDto> pdfObjects = objects.stream()
				.filter(obj -> obj.getKey() != null && obj.getKey().endsWith(".pdf")).toList();

		if (pdfObjects.isEmpty()) {
			throw new InvalidTicketException("No se encontraron tickets para el prefijo: " + prefix);
		}

		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
				ZipOutputStream zipOut = new ZipOutputStream(baos)) {

			for (S3ObjectDto object : pdfObjects) {
				byte[] content = awsS3Service.downloadAsBytes(bucket, object.getKey());
				ZipEntry entry = new ZipEntry(object.getKey());
				zipOut.putNextEntry(entry);
				zipOut.write(content);
				zipOut.closeEntry();
			}

			zipOut.finish();
			return baos.toByteArray();

		} catch (IOException e) {
			throw new S3UploadException("Error al generar el ZIP de tickets: " + e.getMessage(), e);
		}
	}

	private void validateTicketRequest(TicketRequestDto request) {

		if (request == null) {
			throw new InvalidTicketException("El cuerpo del ticket es obligatorio");
		}
		if (isBlank(request.getEventId())) {
			throw new InvalidTicketException("eventId es obligatorio");
		}
		if (isBlank(request.getEventName())) {
			throw new InvalidTicketException("eventName es obligatorio");
		}
		if (isBlank(request.getEventDate())) {
			throw new InvalidTicketException("eventDate es obligatorio");
		}
		if (isBlank(request.getVenue())) {
			throw new InvalidTicketException("venue es obligatorio");
		}
		if (isBlank(request.getUserId())) {
			throw new InvalidTicketException("userId es obligatorio");
		}
		if (isBlank(request.getUserName())) {
			throw new InvalidTicketException("userName es obligatorio");
		}
		if (isBlank(request.getUserEmail())) {
			throw new InvalidTicketException("userEmail es obligatorio");
		}
		if (isBlank(request.getTicketId())) {
			throw new InvalidTicketException("ticketId es obligatorio");
		}
		if (isBlank(request.getZone())) {
			throw new InvalidTicketException("zone es obligatorio");
		}
		if (request.getPrice() == null) {
			throw new InvalidTicketException("price es obligatorio");
		}
	}

	private int resolveQuantity(Integer quantity) {
		if (quantity == null || quantity < 1) {
			return 1;
		}
		return quantity;
	}

	private String buildTicketCode(String baseTicketId, int index) {
		String base = normalizeTicketCode(baseTicketId);
		return index == 1 ? base : base + "_" + index;
	}

	private String normalizeTicketCode(String ticketId) {
		if (ticketId == null) {
			return null;
		}
		return ticketId.endsWith(".pdf") ? ticketId.substring(0, ticketId.length() - 4) : ticketId;
	}

	private TicketRequestDto copyWithTicketId(TicketRequestDto source, String ticketCode) {
		TicketRequestDto copy = new TicketRequestDto();
		copy.setEventId(source.getEventId());
		copy.setEventName(source.getEventName());
		copy.setEventDate(source.getEventDate());
		copy.setVenue(source.getVenue());
		copy.setUserId(source.getUserId());
		copy.setUserName(source.getUserName());
		copy.setUserEmail(source.getUserEmail());
		copy.setTicketId(ticketCode);
		copy.setZone(source.getZone());
		copy.setPrice(source.getPrice());
		copy.setQuantity(1);
		return copy;
	}

	private TicketResponseDto toResponse(String key, TicketRequestDto request, Long reservationId, String ticketCode) {
		return TicketResponseDto.builder().eventId(request.getEventId()).eventName(request.getEventName())
				.eventDate(request.getEventDate()).venue(request.getVenue()).userId(request.getUserId())
				.userName(request.getUserName()).userEmail(request.getUserEmail()).ticketId(ticketCode)
				.zone(request.getZone()).price(request.getPrice()).reservationId(reservationId).s3Key(key)
				.bucket(bucket).build();
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
