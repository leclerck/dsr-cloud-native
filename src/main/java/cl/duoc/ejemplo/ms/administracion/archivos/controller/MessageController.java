package cl.duoc.ejemplo.ms.administracion.archivos.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.ConsumeResultDto;
import cl.duoc.ejemplo.ms.administracion.archivos.messaging.consumer.TicketMessageConsumerService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
public class MessageController {

	private final TicketMessageConsumerService consumerService;

	/**
	 * Consume manualmente los mensajes pendientes de la cola principal y los guarda
	 * en Oracle. Los mensajes con la palabra "error" se envian a la DLQ.
	 */
	@PostMapping("/consume")
	public ResponseEntity<ConsumeResultDto> consumePending() {
		return ResponseEntity.ok(consumerService.consumePending());
	}
}
