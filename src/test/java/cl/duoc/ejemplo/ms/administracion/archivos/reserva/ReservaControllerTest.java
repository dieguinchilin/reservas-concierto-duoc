package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import cl.duoc.ejemplo.ms.administracion.archivos.service.AwsS3Service;
import cl.duoc.ejemplo.ms.administracion.archivos.service.EfsService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReservaControllerTest {

    private TicketPdfService pdfService;
    private EfsService efsService;
    private AwsS3Service s3Service;
    private ReservaRepository repository;
    private TicketProducer ticketProducer;
    private TicketAsincronoService ticketAsincronoService;
    private ReservaController controller;

    private Authentication admin;
    private Authentication cliente;

    private static final String NOMBRE = "Juan Perez";
    private static final String CORREO = "juan@correo.cl";
    private static final String EVENTO = "Concierto de Rock 2026";
    private static final String BUCKET = "bucket-prueba";

    private final byte[] pdf = {1, 2, 3};

    @BeforeEach
    void configurar() {

        pdfService = mock(TicketPdfService.class);
        efsService = mock(EfsService.class);
        s3Service = mock(AwsS3Service.class);
        repository = mock(ReservaRepository.class);
        ticketProducer = mock(TicketProducer.class);
        ticketAsincronoService = mock(TicketAsincronoService.class);

        controller = new ReservaController(
                pdfService,
                efsService,
                s3Service,
                repository,
                ticketProducer,
                ticketAsincronoService);

        ReflectionTestUtils.setField(
                controller, "bucket", BUCKET);

        ReflectionTestUtils.setField(
                controller, "subirS3", false);

        admin = new UsernamePasswordAuthenticationToken(
                "admin",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        cliente = new UsernamePasswordAuthenticationToken(
                "juan",
                null,
                List.of(new SimpleGrantedAuthority("ROLE_CLIENTE")));
    }

    // GENERACION DE TICKETS

    @Test
    void debeGenerarTicketCorrectamente() throws Exception {

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        var respuesta = controller.generarTicket(
                solicitudValida());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertArrayEquals(pdf, respuesta.getBody());

        assertNotNull(
                respuesta.getHeaders().getFirst("X-Reserva-Id"));

        verify(repository).guardar(any(Reserva.class));

        verify(efsService).guardarTicketPdf(
                anyString(), eq(pdf));
    }

    @Test
    void debeGenerarTicketYSubirAS3() throws Exception {

        activarS3();

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        var respuesta = controller.generarTicket(
                solicitudValida());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(s3Service).subirTicketPdf(
                eq(BUCKET), anyString(), eq(pdf));
    }

    @Test
    void debeRechazarGeneracionSinBucket() throws Exception {

        activarS3();

        ReflectionTestUtils.setField(
                controller, "bucket", "");

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        var solicitud = solicitudValida();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.generarTicket(solicitud));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                error.getStatusCode());
    }

    // VALIDACIONES DE RESERVAS

    @Test
    void debeRechazarCantidadCero() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, CORREO, EVENTO, 0));
    }

    @Test
    void debeRechazarCantidadNegativa() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, CORREO, EVENTO, -1));
    }

    @Test
    void debeRechazarSolicitudNula() {

        validarSolicitudIncorrecta(null);
    }

    @Test
    void debeRechazarNombreNulo() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        null, CORREO, EVENTO, 2));
    }

    @Test
    void debeRechazarNombreVacio() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        "", CORREO, EVENTO, 2));
    }

    @Test
    void debeRechazarCorreoNulo() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, null, EVENTO, 2));
    }

    @Test
    void debeRechazarCorreoVacio() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, "", EVENTO, 2));
    }

    @Test
    void debeRechazarEventoNulo() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, CORREO, null, 2));
    }

    @Test
    void debeRechazarEventoVacio() {

        validarSolicitudIncorrecta(
                new ReservaController.ReservaSolicitud(
                        NOMBRE, CORREO, "", 2));
    }

    // SUBIDA DE TICKETS A S3

    @Test
    void debeSubirTicketCorrectamente() throws Exception {

        Reserva reserva = prepararReserva();

        String archivo = nombreArchivo(reserva);

        when(efsService.descargarTicketPdf(archivo))
                .thenReturn(pdf);

        var respuesta = controller.subirTicket(
                reserva.getId());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(s3Service).subirTicketPdf(
                BUCKET, "tickets/concierto-de-rock-2026/" + archivo, pdf);
    }

    @Test
    void debeRechazarSubidaSinBucket() throws Exception {

        Reserva reserva = prepararReserva();

        ReflectionTestUtils.setField(
                controller, "bucket", null);

        String id = reserva.getId();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.subirTicket(id));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                error.getStatusCode());
    }

    // DESCARGA DE TICKETS

    @Test
    void debeDescargarTicketDesdeEfs() throws Exception {

        Reserva reserva = prepararReserva();

        when(efsService.descargarTicketPdf(
                nombreArchivo(reserva)))
                .thenReturn(pdf);

        var respuesta = controller.descargarTicket(
                reserva.getId(), null, null, admin);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertArrayEquals(pdf,
                (byte[]) respuesta.getBody());
    }

    @Test
    void debeDescargarTicketDesdeS3() throws Exception {

        activarS3();

        Reserva reserva = prepararReserva();

        when(s3Service.downloadAsBytes(
                BUCKET,
                "tickets/concierto-de-rock-2026/" + nombreArchivo(reserva)))
                .thenReturn(pdf);

        var respuesta = controller.descargarTicket(
                reserva.getId(), null, null, admin);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertArrayEquals(pdf,
                (byte[]) respuesta.getBody());
    }

    @Test
    void debeRechazarReservaInexistente() throws Exception {

        String id = "a5a421f5-69fe-405b-944b-842118bfbc25";

        when(repository.buscarPorId(id))
                .thenReturn(Optional.empty());

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.descargarTicket(
                        id, null, null, admin));

        assertEquals(HttpStatus.NOT_FOUND,
                error.getStatusCode());
    }

    @Test
    void debeRechazarIdentificadorIncorrecto() {

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.descargarTicket(
                        "id-invalido", null, null, admin));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());
    }

    // LISTADO Y FILTROS

    @Test
    void debeListarReservas() throws Exception {

        when(repository.listarTodas())
                .thenReturn(List.of());

        var respuesta = controller.descargarTicket(
                null, null, null, admin);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals(List.of(), respuesta.getBody());
    }

    @Test
    void debeListarReservasExistentes() throws Exception {

        Reserva reserva = crearReserva();

        when(repository.listarTodas())
                .thenReturn(List.of(reserva));

        var respuesta = controller.descargarTicket(
                null, null, null, admin);

        assertEquals(List.of(reserva),
                respuesta.getBody());
    }

    @Test
    void debeFiltrarPorCorreo() throws Exception {

        Reserva primera = crearReserva();

        Reserva segunda = new Reserva(
                "Maria",
                "maria@correo.cl",
                EVENTO,
                3);

        when(repository.listarTodas())
                .thenReturn(List.of(primera, segunda));

        var respuesta = controller.descargarTicket(
                null, CORREO, null, admin);

        assertEquals(List.of(primera),
                respuesta.getBody());
    }

    @Test
    void debeFiltrarPorEvento() throws Exception {

        Reserva primera = crearReserva();

        Reserva segunda = new Reserva(
                "Maria",
                "maria@correo.cl",
                "Festival de Jazz",
                3);

        when(repository.listarTodas())
                .thenReturn(List.of(primera, segunda));

        var respuesta = controller.descargarTicket(
                null, null, EVENTO, admin);

        assertEquals(List.of(primera),
                respuesta.getBody());
    }

    @Test
    void debeFiltrarPorCorreoYEvento() throws Exception {

        Reserva reserva = crearReserva();

        when(repository.listarTodas())
                .thenReturn(List.of(reserva));

        var respuesta = controller.descargarTicket(
                null, CORREO, EVENTO, admin);

        assertEquals(List.of(reserva),
                respuesta.getBody());
    }

    @Test
    void debeRetornarListaSinCoincidencias() throws Exception {

        when(repository.listarTodas())
                .thenReturn(List.of(crearReserva()));

        var respuesta = controller.descargarTicket(
                "", "otro@correo.cl", EVENTO, admin);

        assertEquals(List.of(), respuesta.getBody());
    }

    // NUEVAS PRUEBAS DE SEGURIDAD

    @Test
    void clienteDebeDescargarSuPropioTicket()
            throws Exception {

        Reserva reserva = prepararReserva();

        when(efsService.descargarTicketPdf(
                nombreArchivo(reserva)))
                .thenReturn(pdf);

        var respuesta = controller.descargarTicket(
                reserva.getId(), null, null, cliente);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertArrayEquals(pdf,
                (byte[]) respuesta.getBody());
    }

    @Test
    void clienteNoDebeDescargarTicketAjeno()
            throws Exception {

        Reserva reserva = new Reserva(
                "Maria",
                "maria@correo.cl",
                EVENTO,
                3);

        when(repository.buscarPorId(reserva.getId()))
                .thenReturn(Optional.of(reserva));

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.descargarTicket(
                        reserva.getId(),
                        null,
                        null,
                        cliente));

        assertEquals(HttpStatus.FORBIDDEN,
                error.getStatusCode());

        verifyNoInteractions(efsService, s3Service);
        verifyNoInteractions(ticketProducer);
    }

    @Test
    void clienteSoloDebeListarSusReservas()
            throws Exception {

        Reserva propia = crearReserva();

        Reserva ajena = new Reserva(
                "Maria",
                "maria@correo.cl",
                EVENTO,
                3);

        when(repository.listarTodas())
                .thenReturn(List.of(propia, ajena));

        var respuesta = controller.descargarTicket(
                null, null, null, cliente);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals(List.of(propia),
                respuesta.getBody());
    }

    @Test
    void clienteNoDebeConsultarCorreoAjeno() {

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.descargarTicket(
                        null,
                        "maria@correo.cl",
                        null,
                        cliente));

        assertEquals(HttpStatus.FORBIDDEN,
                error.getStatusCode());

        verifyNoInteractions(repository);
        verifyNoInteractions(ticketProducer);
    }

    @Test
    void administradorDebeListarTodasLasReservas()
            throws Exception {

        Reserva primera = crearReserva();

        Reserva segunda = new Reserva(
                "Maria",
                "maria@correo.cl",
                EVENTO,
                3);

        when(repository.listarTodas())
                .thenReturn(List.of(primera, segunda));

        var respuesta = controller.descargarTicket(
                null, null, null, admin);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals(List.of(primera, segunda),
                respuesta.getBody());
    }

    @Test
    void debeRechazarDescargaSinAutenticacion() {

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.descargarTicket(
                        null, null, null, null));

        assertEquals(HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        verifyNoInteractions(repository);
    }

    // MODIFICACION DE RESERVAS

    @Test
    void debeModificarReserva() throws Exception {

        Reserva reserva = prepararReservaProcesada();

        when(pdfService.generarTicket(reserva))
                .thenReturn(pdf);

        var solicitud =
                new ReservaController.ReservaSolicitud(
                        "Maria",
                        "maria@correo.cl",
                        EVENTO,
                        5);

        var respuesta = controller.modificarReserva(
                reserva.getId(), solicitud);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals("Maria",
                reserva.getNombreCliente());

        assertEquals(5,
                reserva.getCantidadEntradas());

        verify(repository).guardar(reserva);

        verify(efsService).guardarTicketPdf(
                nombreArchivo(reserva), pdf);

        ArgumentCaptor<TicketAsincrono> captor =
                ArgumentCaptor.forClass(TicketAsincrono.class);

        verify(ticketAsincronoService).guardar(
                captor.capture());

        TicketAsincrono ticket = captor.getValue();

        assertEquals(reserva.getId(), ticket.getId());
        assertEquals("Maria", ticket.getNombreCliente());
        assertEquals("maria@correo.cl", ticket.getCorreoCliente());
        assertEquals(EVENTO, ticket.getNombreEvento());
        assertEquals(5, ticket.getCantidadEntradas());
        assertEquals("PROCESADO", ticket.getEstado());
    }

    @Test
    void debeModificarReservaEnS3() throws Exception {

        activarS3();

        Reserva reserva = prepararReservaProcesada();

        when(pdfService.generarTicket(reserva))
                .thenReturn(pdf);

        var respuesta = controller.modificarReserva(
                reserva.getId(), solicitudValida());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(s3Service).subirTicketPdf(
                BUCKET,
                "tickets/concierto-de-rock-2026/" + nombreArchivo(reserva),
                pdf);

        ArgumentCaptor<TicketAsincrono> captor =
                ArgumentCaptor.forClass(TicketAsincrono.class);

        verify(ticketAsincronoService).guardar(
                captor.capture());

        assertEquals(
                "s3://" + BUCKET + "/tickets/concierto-de-rock-2026/"
                        + nombreArchivo(reserva),
                captor.getValue().getRutaS3());
    }

    @Test
    void debeRechazarModificacionInvalida() {

        Reserva reserva = crearReserva();

        var solicitud =
                new ReservaController.ReservaSolicitud(
                        NOMBRE, CORREO, EVENTO, 0);

        String id = reserva.getId();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.modificarReserva(
                        id, solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());
    }

    @Test
    void debeRechazarModificacionDeTicketPendiente()
            throws Exception {

        Reserva reserva = prepararReserva();

        when(ticketAsincronoService.buscarPorId(
                reserva.getId()))
                .thenReturn(Optional.empty());

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.modificarReserva(
                        reserva.getId(), solicitudValida()));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());

        verify(ticketAsincronoService, never())
                .guardar(any(TicketAsincrono.class));

        verify(repository, never())
                .guardar(any(Reserva.class));

        verifyNoInteractions(ticketProducer);
    }

    // ELIMINACION DE RESERVAS

    @Test
    void debeEliminarReserva() throws Exception {

        Reserva reserva = prepararReservaProcesada();

        var respuesta = controller.eliminarReserva(
                reserva.getId());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(efsService).eliminarTicketPdf(
                nombreArchivo(reserva));

        verify(ticketAsincronoService).eliminar(
                reserva.getId());

        verify(repository).eliminar(
                reserva.getId());
    }

    @Test
    void debeEliminarReservaDesdeS3() throws Exception {

        activarS3();

        Reserva reserva = prepararReservaProcesada();

        var respuesta = controller.eliminarReserva(
                reserva.getId());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(s3Service).deleteObject(
                BUCKET,
                "tickets/concierto-de-rock-2026/" + nombreArchivo(reserva));

        verify(efsService).eliminarTicketPdf(
                nombreArchivo(reserva));

        verify(ticketAsincronoService).eliminar(
                reserva.getId());

        verify(repository).eliminar(
                reserva.getId());
    }

    @Test
    void debeRechazarEliminacionDeTicketPendiente()
            throws Exception {

        Reserva reserva = prepararReserva();

        when(ticketAsincronoService.buscarPorId(
                reserva.getId()))
                .thenReturn(Optional.empty());

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.eliminarReserva(
                        reserva.getId()));

        assertEquals(HttpStatus.CONFLICT,
                error.getStatusCode());

        verify(ticketAsincronoService, never())
                .eliminar(anyString());

        verify(repository, never())
                .eliminar(anyString());

        verifyNoInteractions(ticketProducer);
    }

    // ESTADISTICAS

    @Test
    void debeObtenerEstadisticas() throws Exception {

        when(repository.listarTodas())
                .thenReturn(List.of(crearReserva()));

        var respuesta = controller.obtenerEstadisticas();

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        Map<?, ?> datos = assertInstanceOf(
                Map.class, respuesta.getBody());

        assertEquals(1, datos.get("totalReservas"));
        assertEquals(2, datos.get("totalEntradas"));
    }

    @Test
    void debeObtenerEstadisticasVacias() throws Exception {

        when(repository.listarTodas())
                .thenReturn(List.of());

        var respuesta = controller.obtenerEstadisticas();

        Map<?, ?> datos = assertInstanceOf(
                Map.class, respuesta.getBody());

        assertEquals(0, datos.get("totalReservas"));
        assertEquals(0, datos.get("totalEntradas"));
    }

    @Test
    void debeCalcularEstadisticasPorEvento() throws Exception {

        Reserva primera = crearReserva();

        Reserva segunda = new Reserva(
                "Maria",
                "maria@correo.cl",
                EVENTO,
                3);

        when(repository.listarTodas())
                .thenReturn(List.of(primera, segunda));

        var respuesta = controller.obtenerEstadisticas();

        Map<?, ?> datos = assertInstanceOf(
                Map.class, respuesta.getBody());

        assertEquals(2, datos.get("totalReservas"));
        assertEquals(5, datos.get("totalEntradas"));

        assertEquals(
                Map.of(EVENTO, 5),
                datos.get("entradasPorEvento"));

        assertEquals(
                Map.of(EVENTO, 2L),
                datos.get("reservasPorEvento"));
    }

    // PRUEBAS RABBITMQ

    @Test
    void debeEnviarTicketARabbitMQ() throws Exception {

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        var respuesta = controller.generarTicket(
                solicitudValida());

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(ticketProducer).enviarTicket(
                any(TicketAsincrono.class));
    }

    @Test
    void debeEnviarDatosCorrectosARabbitMQ() throws Exception {

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        var respuesta = controller.generarTicket(
                solicitudValida());

        ArgumentCaptor<TicketAsincrono> captor =
                ArgumentCaptor.forClass(TicketAsincrono.class);

        verify(ticketProducer).enviarTicket(
                captor.capture());

        TicketAsincrono ticket = captor.getValue();

        assertNotNull(ticket.getId());

        assertEquals(
                respuesta.getHeaders().getFirst("X-Reserva-Id"),
                ticket.getId());

        assertEquals(NOMBRE, ticket.getNombreCliente());
        assertEquals(CORREO, ticket.getCorreoCliente());
        assertEquals(EVENTO, ticket.getNombreEvento());
        assertEquals(2, ticket.getCantidadEntradas());
        assertEquals("PENDIENTE", ticket.getEstado());

        assertNotNull(ticket.getFechaReserva());
    }

    @Test
    void debeEnviarRutaS3ARabbitMQ() throws Exception {

        activarS3();

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenReturn(pdf);

        controller.generarTicket(solicitudValida());

        ArgumentCaptor<TicketAsincrono> captor =
                ArgumentCaptor.forClass(TicketAsincrono.class);

        verify(ticketProducer).enviarTicket(
                captor.capture());

        TicketAsincrono ticket = captor.getValue();

        assertEquals(
                "s3://" + BUCKET + "/tickets/concierto-de-rock-2026/ticket-"
                        + ticket.getId() + ".pdf",
                ticket.getRutaS3());
    }

    @Test
    void debeRechazarSolicitudInvalidaSinPublicar() {

        assertThrows(
                ResponseStatusException.class,
                () -> controller.generarTicket(
                        new ReservaController.ReservaSolicitud(
                                NOMBRE, CORREO, EVENTO, 0)));

        verifyNoInteractions(ticketProducer);

        verify(ticketProducer, never())
                .enviarTicket(any(TicketAsincrono.class));
    }

    @Test
    void debeRechazarFalloDeGeneracionSinPublicar()
            throws Exception {

        when(pdfService.generarTicket(any(Reserva.class)))
                .thenThrow(new IllegalStateException(
                        "Error al generar PDF"));

        assertThrows(
                IllegalStateException.class,
                () -> controller.generarTicket(
                        solicitudValida()));

        verifyNoInteractions(ticketProducer);

        verify(ticketProducer, never())
                .enviarTicket(any(TicketAsincrono.class));
    }


    @Test
    void debeDescargarTicketAntiguoDesdeS3() throws Exception {

        activarS3();

        Reserva reserva = prepararReserva();

        String claveAntigua =
                "tickets/" + nombreArchivo(reserva);

        when(s3Service.existeObjeto(BUCKET, claveAntigua))
                .thenReturn(true);

        when(s3Service.downloadAsBytes(BUCKET, claveAntigua))
                .thenReturn(pdf);

        var respuesta = controller.descargarTicket(
                reserva.getId(), null, null, admin);

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        assertArrayEquals(pdf, (byte[]) respuesta.getBody());

        verify(s3Service).downloadAsBytes(BUCKET, claveAntigua);
    }

    @Test
    void debeDescargarTicketOrganizadoPorEvento() throws Exception {

        activarS3();

        Reserva reserva = prepararReserva();

        String claveNueva =
                "tickets/concierto-de-rock-2026/"
                        + nombreArchivo(reserva);

        when(s3Service.existeObjeto(BUCKET, claveNueva))
                .thenReturn(true);

        when(s3Service.downloadAsBytes(BUCKET, claveNueva))
                .thenReturn(pdf);

        var respuesta = controller.descargarTicket(
                reserva.getId(), null, null, cliente);

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        assertArrayEquals(pdf, (byte[]) respuesta.getBody());

        verify(s3Service).downloadAsBytes(BUCKET, claveNueva);

        verify(s3Service, never()).downloadAsBytes(
                BUCKET, "tickets/" + nombreArchivo(reserva));
    }

    @Test
    void debeCambiarTicketDeCarpetaAlModificarEvento()
            throws Exception {

        activarS3();

        Reserva reserva = prepararReservaProcesada();

        String claveAnterior =
                "tickets/concierto-de-rock-2026/"
                        + nombreArchivo(reserva);

        String claveNueva =
                "tickets/festival-de-musica-2027/"
                        + nombreArchivo(reserva);

        when(s3Service.existeObjeto(BUCKET, claveAnterior))
                .thenReturn(true);

        when(pdfService.generarTicket(reserva))
                .thenReturn(pdf);

        var solicitud =
                new ReservaController.ReservaSolicitud(
                        NOMBRE,
                        CORREO,
                        "Festival de Musica 2027",
                        3);

        var respuesta = controller.modificarReserva(
                reserva.getId(), solicitud);

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        assertEquals("Festival de Musica 2027",
                reserva.getNombreEvento());

        verify(s3Service).subirTicketPdf(
                BUCKET, claveNueva, pdf);

        verify(s3Service).deleteObject(
                BUCKET, claveAnterior);

        ArgumentCaptor<TicketAsincrono> captor =
                ArgumentCaptor.forClass(TicketAsincrono.class);

        verify(ticketAsincronoService).guardar(captor.capture());

        assertEquals(
                "s3://" + BUCKET + "/" + claveNueva,
                captor.getValue().getRutaS3());
    }

    // METODOS AUXILIARES

    private Reserva crearReserva() {

        return new Reserva(
                NOMBRE, CORREO, EVENTO, 2);
    }

    private Reserva prepararReserva() throws Exception {

        Reserva reserva = crearReserva();

        when(repository.buscarPorId(reserva.getId()))
                .thenReturn(Optional.of(reserva));

        return reserva;
    }

    private Reserva prepararReservaProcesada()
            throws Exception {

        Reserva reserva = prepararReserva();

        TicketAsincrono ticket = new TicketAsincrono();

        ticket.setId(reserva.getId());
        ticket.setNombreCliente(reserva.getNombreCliente());
        ticket.setCorreoCliente(reserva.getCorreoCliente());
        ticket.setNombreEvento(reserva.getNombreEvento());
        ticket.setCantidadEntradas(reserva.getCantidadEntradas());
        ticket.setFechaReserva(LocalDateTime.now());
        ticket.setEstado("PROCESADO");

        when(ticketAsincronoService.buscarPorId(
                reserva.getId()))
                .thenReturn(Optional.of(ticket));

        return reserva;
    }

    private ReservaController.ReservaSolicitud solicitudValida() {

        return new ReservaController.ReservaSolicitud(
                NOMBRE, CORREO, EVENTO, 2);
    }

    private String nombreArchivo(Reserva reserva) {

        return "ticket-" + reserva.getId() + ".pdf";
    }

    private void activarS3() {

        ReflectionTestUtils.setField(
                controller, "subirS3", true);
    }

    private void validarSolicitudIncorrecta(
            ReservaController.ReservaSolicitud solicitud) {

        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.generarTicket(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST,
                error.getStatusCode());
    }
}