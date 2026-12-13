package cl.duoc.ejemplo.ms.administracion.archivos.config;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import cl.duoc.ejemplo.ms.administracion.archivos.reserva.ReservaController;
import cl.duoc.ejemplo.ms.administracion.archivos.reserva.ReservaRepository;
import cl.duoc.ejemplo.ms.administracion.archivos.reserva.TicketPdfService;
import cl.duoc.ejemplo.ms.administracion.archivos.reserva.TicketProducer;
import cl.duoc.ejemplo.ms.administracion.archivos.reserva.TicketAsincronoService;
import cl.duoc.ejemplo.ms.administracion.archivos.service.AwsS3Service;
import cl.duoc.ejemplo.ms.administracion.archivos.service.EfsService;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReservaController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("local")
@TestPropertySource(properties = {
    "APP_CLIENTE_PASSWORD=cliente-test-2026",
    "APP_ADMIN_PASSWORD=admin-test-2026"
})
class SecurityConfigTest {

    private static final String RUTA_ESTADISTICAS =
            "/api/reservas/estadisticas";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReservaRepository reservaRepository;

    @MockBean
    private TicketPdfService ticketPdfService;

    @MockBean
    private AwsS3Service awsS3Service;

    @MockBean
    private EfsService efsService;

    @MockBean
    private TicketProducer ticketProducer;

    @MockBean
    private TicketAsincronoService ticketAsincronoService;

    @Test
    void debeRechazarUsuarioSinAutenticacion()
            throws Exception {

        mockMvc.perform(get(RUTA_ESTADISTICAS))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void debeRechazarCredencialesIncorrectas()
            throws Exception {

        mockMvc.perform(get(RUTA_ESTADISTICAS)
                .with(httpBasic("admin", "incorrecta")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void debeDenegarEstadisticasAlCliente()
            throws Exception {

        mockMvc.perform(get(RUTA_ESTADISTICAS)
                .with(httpBasic(
                        "cliente", "cliente-test-2026")))
                .andExpect(status().isForbidden());
    }

    @Test
    void debePermitirEstadisticasAlAdministrador()
            throws Exception {

        when(reservaRepository.listarTodas())
                .thenReturn(List.of());

        mockMvc.perform(get(RUTA_ESTADISTICAS)
                .with(httpBasic(
                        "admin", "admin-test-2026")))
                .andExpect(status().isOk());
    }

    @Test
    void debeRechazarUsuarioInexistente()
            throws Exception {

        mockMvc.perform(get(RUTA_ESTADISTICAS)
                .with(httpBasic("desconocido", "123456")))
                .andExpect(status().isUnauthorized());
    }
}