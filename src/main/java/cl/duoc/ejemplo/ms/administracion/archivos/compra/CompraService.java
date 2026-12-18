package cl.duoc.ejemplo.ms.administracion.archivos.compra;

import cl.duoc.ejemplo.ms.administracion.archivos.evento.Evento;
import cl.duoc.ejemplo.ms.administracion.archivos.evento.EventoService;
import cl.duoc.ejemplo.ms.administracion.archivos.reserva.ReservaController;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class CompraService {

    private final EventoService eventoService;
    private final ReservaController reservaController;

    public CompraService(
            EventoService eventoService,
            ReservaController reservaController) {

        this.eventoService = eventoService;
        this.reservaController = reservaController;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> generarResumen(
            Long eventoId, int cantidadEntradas) {

        Evento evento = validarEvento(
                eventoId, cantidadEntradas);

        BigDecimal precioUnitario = evento.getPrecio();

        BigDecimal precioTotal = precioUnitario.multiply(
                BigDecimal.valueOf(cantidadEntradas));

        Map<String, Object> resumen = new LinkedHashMap<>();

        resumen.put("eventoId", evento.getId());
        resumen.put("nombreEvento", evento.getNombre());
        resumen.put("fechaEvento", evento.getFecha());
        resumen.put("cantidadEntradas", cantidadEntradas);
        resumen.put("precioUnitario", precioUnitario);
        resumen.put("precioTotal", precioTotal);
        resumen.put("moneda", "CLP");
        resumen.put("estado", "PENDIENTE_CONFIRMACION");

        return resumen;
    }

    public CompraRespuesta confirmarCompra(
            CompraSolicitud solicitud) throws IOException {

        if (solicitud == null
                || solicitud.nombreCliente() == null
                || solicitud.nombreCliente().isBlank()
                || solicitud.correoCliente() == null
                || solicitud.correoCliente().isBlank()
                || solicitud.cantidadEntradas() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos de compra incorrectos");
        }

        Evento evento = validarEvento(
                solicitud.eventoId(),
                solicitud.cantidadEntradas());

        BigDecimal precioUnitario = evento.getPrecio();

        BigDecimal precioTotal = precioUnitario.multiply(
                BigDecimal.valueOf(
                        solicitud.cantidadEntradas()));

        ReservaController.ReservaSolicitud reserva =
                new ReservaController.ReservaSolicitud(
                        solicitud.nombreCliente(),
                        solicitud.correoCliente(),
                        evento.getNombre(),
                        solicitud.cantidadEntradas());

        ResponseEntity<byte[]> respuesta =
                reservaController.generarTicket(reserva);

        String reservaId = respuesta.getHeaders()
                .getFirst("X-Reserva-Id");

        if (reservaId == null) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se obtuvo el identificador de reserva");
        }

        return new CompraRespuesta(
                reservaId,
                evento.getId(),
                evento.getNombre(),
                evento.getFecha(),
                solicitud.nombreCliente(),
                solicitud.correoCliente(),
                solicitud.cantidadEntradas(),
                precioUnitario,
                precioTotal,
                "PENDIENTE_PROCESAMIENTO");
    }

    private Evento validarEvento(
            Long eventoId, int cantidadEntradas) {

        if (eventoId == null || eventoId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debe seleccionar un evento valido");
        }

        if (cantidadEntradas <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cantidad de entradas debe ser mayor que cero");
        }

        Evento evento = eventoService.buscarPorId(eventoId);

        if (!Boolean.TRUE.equals(evento.getDisponible())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El evento no esta disponible");
        }

        return evento;
    }
}