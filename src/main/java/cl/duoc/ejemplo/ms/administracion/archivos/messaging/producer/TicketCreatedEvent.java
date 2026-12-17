package cl.duoc.ejemplo.ms.administracion.archivos.messaging.producer;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketResponseDto;

/**
 * Evento interno de Spring publicado por cada ticket creado. Se envia a RabbitMQ
 * solo cuando la transaccion de base de datos hace commit.
 */
public record TicketCreatedEvent(TicketResponseDto ticket) {
}
