package cl.duoc.ejemplo.ms.administracion.archivos.messaging.producer;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketEventPublisher {

	private final RabbitTemplate rabbitTemplate;

	@Value("${app.rabbitmq.exchange}")
	private String exchange;

	@Value("${app.rabbitmq.routing-key}")
	private String routingKey;

	/**
	 * Publica un mensaje por ticket creado después del commit de la transacción
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onTicketCreated(TicketCreatedEvent event) {
		try {
			rabbitTemplate.convertAndSend(exchange, routingKey, event.ticket());
			log.info("Evento de ticket publicado en RabbitMQ: ticketId={}", event.ticket().getTicketId());
		} catch (AmqpException e) {
			log.error("No se pudo publicar el evento del ticket {}: {}", event.ticket().getTicketId(),
					e.getMessage());
		}
	}
}
