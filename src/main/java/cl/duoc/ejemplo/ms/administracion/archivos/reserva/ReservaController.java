package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import cl.duoc.ejemplo.ms.administracion.archivos.service.AwsS3Service;
import cl.duoc.ejemplo.ms.administracion.archivos.service.EfsService;

@RestController
@RequestMapping("/api/reservas")
public class ReservaController {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ReservaController.class);

    private static final String TICKETS = "tickets/";
    private static final String MENSAJE = "mensaje";

    private final TicketPdfService ticketPdfService;
    private final EfsService efsService;
    private final AwsS3Service awsS3Service;
    private final ReservaRepository repository;
    private final TicketProducer ticketProducer;
    private final TicketAsincronoService ticketAsincronoService;

    @Value("${reservas.bucket:}")
    private String bucket;

    @Value("${reservas.subir-s3:false}")
    private boolean subirS3;

    public ReservaController(
            TicketPdfService ticketPdfService,
            EfsService efsService,
            AwsS3Service awsS3Service,
            ReservaRepository repository,
            TicketProducer ticketProducer,
            TicketAsincronoService ticketAsincronoService) {

        this.ticketPdfService = ticketPdfService;
        this.efsService = efsService;
        this.awsS3Service = awsS3Service;
        this.repository = repository;
        this.ticketProducer = ticketProducer;
        this.ticketAsincronoService = ticketAsincronoService;
    }

    // GENERAR TICKET
    @PostMapping("/ticket")
    public ResponseEntity<byte[]> generarTicket(
            @RequestBody ReservaSolicitud solicitud)
            throws IOException {

        String reservaId = null;

        try {

            validarSolicitud(solicitud);

            Reserva reserva = new Reserva(
                    solicitud.nombreCliente(),
                    solicitud.correoCliente(),
                    solicitud.nombreEvento(),
                    solicitud.cantidadEntradas());

            reservaId = reserva.getId();

            byte[] pdf = ticketPdfService.generarTicket(reserva);

            String archivo = nombreArchivo(reserva.getId());

            efsService.guardarTicketPdf(archivo, pdf);

            String rutaS3 = null;

            if (subirS3) {

                validarBucket();

                String claveS3 = generarClaveS3(reserva);

                awsS3Service.subirTicketPdf(
                        bucket, claveS3, pdf);

                rutaS3 = "s3://" + bucket + "/" + claveS3;

                LOGGER.info(
                        "Ticket organizado por evento en S3: {}",
                        rutaS3);
            }

            repository.guardar(reserva);

            TicketAsincrono ticket = new TicketAsincrono();

            ticket.setId(reserva.getId());
            ticket.setNombreCliente(reserva.getNombreCliente());
            ticket.setCorreoCliente(reserva.getCorreoCliente());
            ticket.setNombreEvento(reserva.getNombreEvento());
            ticket.setCantidadEntradas(reserva.getCantidadEntradas());
            ticket.setFechaReserva(LocalDateTime.now());
            ticket.setEstado("PENDIENTE");
            ticket.setRutaS3(rutaS3);

            ticketProducer.enviarTicket(ticket);

            return ResponseEntity.ok()
                    .header("X-Reserva-Id", reserva.getId())
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + archivo + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);

        } catch (IOException | RuntimeException e) {

            registrarError(reservaId, e);
            throw e;
        }
    }

    // SUBIR TICKET A S3
    @PostMapping("/subir")
    public ResponseEntity<Map<String, String>> subirTicket(
            @RequestParam String id) throws IOException {

        try {

            Reserva reserva = buscarReserva(id);

            validarBucket();

            String archivo = nombreArchivo(reserva.getId());

            String claveS3 = resolverClaveS3(reserva);

            byte[] pdf = efsService.descargarTicketPdf(archivo);

            awsS3Service.subirTicketPdf(
                    bucket, claveS3, pdf);

            ticketAsincronoService.buscarPorId(id)
                    .ifPresent(ticket -> {

                ticket.setRutaS3(
                        "s3://" + bucket + "/" + claveS3);

                ticketAsincronoService.guardar(ticket);
            });

            return ResponseEntity.ok(Map.of(
                    MENSAJE, "Ticket subido correctamente a S3",
                    "id", reserva.getId(),
                    "archivo", archivo,
                    "rutaS3", "s3://" + bucket + "/" + claveS3));

        } catch (IOException | RuntimeException e) {

            registrarError(id, e);
            throw e;
        }
    }

    // DESCARGAR Y BUSCAR TICKETS
    @GetMapping("/descargar")
    public ResponseEntity<Object> descargarTicket(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String correo,
            @RequestParam(required = false) String evento,
            Authentication authentication)
            throws IOException {

        try {

            if (authentication == null
                    || !authentication.isAuthenticated()
                    || "anonymousUser".equals(
                            authentication.getPrincipal())) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Usuario no autenticado");
            }

            boolean administrador =
                    authentication.getAuthorities()
                            .stream()
                            .anyMatch(a ->
                                    "ROLE_ADMIN".equals(
                                            a.getAuthority()));

            String correoAutenticado = administrador
                    ? null
                    : obtenerCorreoAutenticado(authentication);

            if (!administrador
                    && (correoAutenticado == null
                    || correoAutenticado.isBlank())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "No fue posible identificar al usuario");
            }

            if (!administrador
                    && correo != null
                    && !correo.equalsIgnoreCase(
                            correoAutenticado)) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "No tiene permiso para consultar estos tickets");
            }

            if (id != null && !id.isBlank()) {

                Reserva reserva = buscarReserva(id);

                if (!administrador
                        && !reserva.getCorreoCliente()
                                .equalsIgnoreCase(
                                        correoAutenticado)) {

                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "No tiene permiso para descargar este ticket");
                }

                String archivo = nombreArchivo(reserva.getId());

                byte[] pdf;

                if (subirS3) {

                    validarBucket();

                    String claveS3 = resolverClaveS3(reserva);

                    pdf = awsS3Service.downloadAsBytes(
                            bucket, claveS3);

                } else {

                    pdf = efsService.descargarTicketPdf(archivo);
                }

                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + archivo + "\"")
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(pdf);
            }

            String correoFiltro = administrador
                    ? correo
                    : correoAutenticado;

            List<Reserva> reservas = repository.listarTodas()
                    .stream()
                    .filter(r -> correoFiltro == null
                            || r.getCorreoCliente()
                                    .equalsIgnoreCase(correoFiltro))
                    .filter(r -> evento == null
                            || r.getNombreEvento()
                                    .equalsIgnoreCase(evento))
                    .toList();

            return ResponseEntity.ok(reservas);

        } catch (IOException | RuntimeException e) {

            registrarError(id, e);
            throw e;
        }
    }

    // MODIFICAR RESERVA
    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> modificarReserva(
            @PathVariable String id,
            @RequestBody ReservaSolicitud solicitud)
            throws IOException {

        try {

            validarSolicitud(solicitud);

            Reserva reserva = buscarReserva(id);

            exigirTicketProcesado(id);

            String claveAnterior = null;

            if (subirS3) {

                validarBucket();

                claveAnterior = resolverClaveS3(reserva);
            }

            reserva.actualizarReserva(
                    solicitud.nombreCliente(),
                    solicitud.correoCliente(),
                    solicitud.nombreEvento(),
                    solicitud.cantidadEntradas());

            byte[] pdf = ticketPdfService.generarTicket(reserva);

            String archivo = nombreArchivo(reserva.getId());

            String claveNueva = generarClaveS3(reserva);

            efsService.guardarTicketPdf(archivo, pdf);

            if (subirS3) {

                awsS3Service.subirTicketPdf(
                        bucket, claveNueva, pdf);
            }

            repository.guardar(reserva);

            ticketAsincronoService.buscarPorId(id)
                    .ifPresent(ticket -> {

                ticket.setNombreCliente(reserva.getNombreCliente());
                ticket.setCorreoCliente(reserva.getCorreoCliente());
                ticket.setNombreEvento(reserva.getNombreEvento());
                ticket.setCantidadEntradas(reserva.getCantidadEntradas());

                if (subirS3) {

                    ticket.setRutaS3(
                            "s3://" + bucket + "/" + claveNueva);
                }

                ticketAsincronoService.guardar(ticket);
            });

            if (subirS3
                    && claveAnterior != null
                    && !claveAnterior.equals(claveNueva)) {

                awsS3Service.deleteObject(
                        bucket, claveAnterior);

                LOGGER.info(
                        "Ticket actualizado desde {} hacia {}",
                        claveAnterior, claveNueva);
            }

            return ResponseEntity.ok(Map.of(
                    MENSAJE, "Reserva modificada correctamente",
                    "reserva", reserva));

        } catch (IOException | RuntimeException e) {

            registrarError(id, e);
            throw e;
        }
    }

    // ELIMINAR RESERVA
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> eliminarReserva(
            @PathVariable String id) throws IOException {

        try {

            Reserva reserva = buscarReserva(id);

            exigirTicketProcesado(id);

            String archivo = nombreArchivo(reserva.getId());

            if (subirS3) {

                validarBucket();

                String claveS3 = resolverClaveS3(reserva);

                awsS3Service.deleteObject(
                        bucket, claveS3);
            }

            efsService.eliminarTicketPdf(archivo);

            ticketAsincronoService.eliminar(reserva.getId());

            repository.eliminar(reserva.getId());

            return ResponseEntity.ok(Map.of(
                    MENSAJE, "Reserva eliminada correctamente",
                    "id", reserva.getId()));

        } catch (IOException | RuntimeException e) {

            registrarError(id, e);
            throw e;
        }
    }

    // ESTADISTICAS
    @GetMapping("/estadisticas")
    public ResponseEntity<Map<String, Object>> obtenerEstadisticas()
            throws IOException {

        try {

            List<Reserva> reservas = repository.listarTodas();

            int totalEntradas = reservas.stream()
                    .mapToInt(Reserva::getCantidadEntradas)
                    .sum();

            Map<String, Integer> entradasPorEvento =
                    reservas.stream()
                            .collect(Collectors.groupingBy(
                                    Reserva::getNombreEvento,
                                    Collectors.summingInt(
                                            Reserva::getCantidadEntradas)));

            Map<String, Long> reservasPorEvento =
                    reservas.stream()
                            .collect(Collectors.groupingBy(
                                    Reserva::getNombreEvento,
                                    Collectors.counting()));

            return ResponseEntity.ok(Map.of(
                    "totalReservas", reservas.size(),
                    "totalEntradas", totalEntradas,
                    "entradasPorEvento", entradasPorEvento,
                    "reservasPorEvento", reservasPorEvento));

        } catch (IOException | RuntimeException e) {

            registrarError(null, e);
            throw e;
        }
    }

    // GENERAR CARPETA SEGURA SEGUN EL EVENTO
    private String generarCarpetaEvento(String nombreEvento) {

        String carpeta = Normalizer.normalize(
                        nombreEvento, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");

        return carpeta.isBlank()
                ? "evento"
                : carpeta;
    }

    // GENERAR UBICACION DEL TICKET EN S3
    private String generarClaveS3(Reserva reserva) {

        return TICKETS
                + generarCarpetaEvento(reserva.getNombreEvento())
                + "/"
                + nombreArchivo(reserva.getId());
    }

    // LOCALIZAR TICKETS NUEVOS Y ANTIGUOS
    private String resolverClaveS3(Reserva reserva) {

        String archivo = nombreArchivo(reserva.getId());

        String claveNueva = generarClaveS3(reserva);

        String claveAntigua = TICKETS + archivo;

        String prefijoBucket = "s3://" + bucket + "/";

        String rutaGuardada = ticketAsincronoService
                .buscarPorId(reserva.getId())
                .map(TicketAsincrono::getRutaS3)
                .orElse(null);

        if (rutaGuardada != null
                && rutaGuardada.startsWith(prefijoBucket)) {

            String claveGuardada =
                    rutaGuardada.substring(prefijoBucket.length());

            if (claveGuardada.startsWith(TICKETS)
                    && (claveGuardada.equals(claveAntigua)
                    || claveGuardada.endsWith("/" + archivo))
                    && awsS3Service.existeObjeto(
                            bucket, claveGuardada)) {

                return claveGuardada;
            }
        }

        if (awsS3Service.existeObjeto(bucket, claveNueva)) {

            return claveNueva;
        }

        if (awsS3Service.existeObjeto(bucket, claveAntigua)) {

            return claveAntigua;
        }

        return claveNueva;
    }

    // REGISTRAR ERRORES SIN PUBLICAR EN LA DLQ
    private void registrarError(String id, Exception error) {

        LOGGER.error(
                "Error en la reserva {}",
                id == null ? "SIN-ID" : id,
                error);
    }

    // OBTENER CORREO DEL USUARIO AUTENTICADO
    private String obtenerCorreoAutenticado(
            Authentication authentication) {

        if (authentication.getPrincipal() instanceof Jwt jwt) {

            String email = jwt.getClaimAsString("email");

            if (email != null && !email.isBlank()) {

                return email;
            }

            List<String> emails =
                    jwt.getClaimAsStringList("emails");

            if (emails != null && !emails.isEmpty()) {

                return emails.get(0);
            }

            return null;
        }

        String nombre = authentication.getName();

        if (nombre == null || nombre.isBlank()) {

            return null;
        }

        return nombre.contains("@")
                ? nombre
                : nombre + "@correo.cl";
    }

    // COMPROBAR QUE EL TICKET FUE PROCESADO
    private void exigirTicketProcesado(String id) {

        if (ticketAsincronoService.buscarPorId(id).isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Debe consumir el ticket en RabbitMQ antes de modificarlo o eliminarlo");
        }
    }

    // NOMBRE DEL ARCHIVO
    private String nombreArchivo(String id) {

        return "ticket-" + id + ".pdf";
    }

    // BUSCAR RESERVA
    private Reserva buscarReserva(String id)
            throws IOException {

        try {

            UUID.fromString(id);

        } catch (IllegalArgumentException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identificador no valido");
        }

        return repository.buscarPorId(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reserva no encontrada"));
    }

    // VALIDAR BUCKET
    private void validarBucket() {

        if (bucket == null || bucket.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Bucket S3 no configurado");
        }
    }

    // VALIDAR SOLICITUD
    private void validarSolicitud(ReservaSolicitud solicitud) {

        if (solicitud == null
                || solicitud.nombreCliente() == null
                || solicitud.nombreCliente().isBlank()
                || solicitud.correoCliente() == null
                || solicitud.correoCliente().isBlank()
                || solicitud.nombreEvento() == null
                || solicitud.nombreEvento().isBlank()
                || solicitud.cantidadEntradas() <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos de reserva incorrectos");
        }
    }

    public record ReservaSolicitud(
            String nombreCliente,
            String correoCliente,
            String nombreEvento,
            int cantidadEntradas) {
    }
}