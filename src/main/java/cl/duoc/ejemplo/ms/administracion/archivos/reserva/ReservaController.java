package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import cl.duoc.ejemplo.ms.administracion.archivos.service.AwsS3Service;
import cl.duoc.ejemplo.ms.administracion.archivos.service.EfsService;

@RestController
@RequestMapping("/api/reservas")
public class ReservaController {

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

                awsS3Service.subirTicketPdf(
                        bucket, TICKETS + archivo, pdf);

                rutaS3 = "s3://" + bucket + "/"
                        + TICKETS + archivo;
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

            byte[] pdf = efsService.descargarTicketPdf(archivo);

            awsS3Service.subirTicketPdf(
                    bucket, TICKETS + archivo, pdf);

            return ResponseEntity.ok(Map.of(
                    MENSAJE, "Ticket subido correctamente a S3",
                    "id", reserva.getId(),
                    "archivo", archivo));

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
            @RequestParam(required = false) String evento)
            throws IOException {

        try {
            if (id != null && !id.isBlank()) {

                Reserva reserva = buscarReserva(id);

                String archivo = nombreArchivo(reserva.getId());

                byte[] pdf;

                if (subirS3) {
                    validarBucket();

                    pdf = awsS3Service.downloadAsBytes(
                            bucket, TICKETS + archivo);
                } else {
                    pdf = efsService.descargarTicketPdf(archivo);
                }

                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=\"" + archivo + "\"")
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(pdf);
            }

            List<Reserva> reservas = repository.listarTodas()
                    .stream()
                    .filter(r -> correo == null
                            || r.getCorreoCliente()
                                    .equalsIgnoreCase(correo))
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

            reserva.actualizarReserva(
                    solicitud.nombreCliente(),
                    solicitud.correoCliente(),
                    solicitud.nombreEvento(),
                    solicitud.cantidadEntradas());

            byte[] pdf = ticketPdfService.generarTicket(reserva);

            String archivo = nombreArchivo(reserva.getId());

            efsService.guardarTicketPdf(archivo, pdf);

            if (subirS3) {
                validarBucket();

                awsS3Service.subirTicketPdf(
                        bucket, TICKETS + archivo, pdf);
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
                            "s3://" + bucket + "/" + TICKETS + archivo);
                }

                ticketAsincronoService.guardar(ticket);
            });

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

                awsS3Service.deleteObject(
                        bucket, TICKETS + archivo);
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

    // REGISTRAR ERRORES EN RABBITMQ
    private void registrarError(String id, Exception error) {

        try {
            ticketProducer.enviarError(
                    id == null ? "SIN-ID" : id,
                    error.getMessage());

        } catch (Exception errorRabbit) {
            System.err.println(
                    "No fue posible registrar el error en RabbitMQ: "
                            + errorRabbit.getMessage());
        }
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