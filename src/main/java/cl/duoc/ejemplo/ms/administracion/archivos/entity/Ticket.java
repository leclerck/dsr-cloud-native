package cl.duoc.ejemplo.ms.administracion.archivos.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "TICKET", uniqueConstraints = {
		@UniqueConstraint(name = "UK_TICKET_EVENT_CODE", columnNames = { "EVENT_ID", "TICKET_CODE" }),
		@UniqueConstraint(name = "UK_TICKET_STORAGE_KEY", columnNames = { "STORAGE_KEY" })
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "RESERVATION_ID", nullable = false)
	private Reservation reservation;

	@Column(name = "TICKET_CODE", nullable = false, length = 100)
	private String ticketCode;

	@Column(name = "EVENT_ID", nullable = false, length = 100)
	private String eventId;

	@Column(name = "EVENT_NAME", length = 255)
	private String eventName;

	@Column(name = "EVENT_DATE", length = 100)
	private String eventDate;

	@Column(name = "VENUE", length = 255)
	private String venue;

	@Column(name = "ZONE", length = 100)
	private String zone;

	@Column(name = "PRICE")
	private Double price;

	@Column(name = "STORAGE_KEY", nullable = false, length = 500)
	private String storageKey;

	@Column(name = "CREATED_AT", nullable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
