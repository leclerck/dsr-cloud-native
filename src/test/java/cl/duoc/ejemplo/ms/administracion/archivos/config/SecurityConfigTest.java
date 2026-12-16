package cl.duoc.ejemplo.ms.administracion.archivos.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.ejemplo.ms.administracion.archivos.controller.TicketController;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.StatsSummaryDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketRequestDto;
import cl.duoc.ejemplo.ms.administracion.archivos.dto.TicketResponseDto;
import cl.duoc.ejemplo.ms.administracion.archivos.service.TicketService;

@WebMvcTest(TicketController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@MockBean
	private TicketService ticketService;

	@MockBean
	private JwtDecoder jwtDecoder;

	@Test
	void whenUnauthenticated_thenReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/tickets/stats"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void whenHealthEndpointWithoutToken_thenNotBlockedBySecurity() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(result -> org.junit.jupiter.api.Assertions.assertNotEquals(401,
						result.getResponse().getStatus()));
	}

	@Test
	void whenAuthenticatedWithJwt_thenReturnsOk() throws Exception {
		when(ticketService.statsByEvent()).thenReturn(new StatsSummaryDto(0, 0, 0, List.of()));

		mockMvc.perform(get("/tickets/stats").with(jwt()))
				.andExpect(status().isOk());
	}

	@Test
	void whenPostWithJwtAndNoCsrf_thenReturnsCreated() throws Exception {
		when(ticketService.generateAndStore(any(TicketRequestDto.class)))
				.thenReturn(List.of(new TicketResponseDto()));

		mockMvc.perform(post("/tickets")
				.with(jwt())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
				.andExpect(status().isCreated());
	}
}
