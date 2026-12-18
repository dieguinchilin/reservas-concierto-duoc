package cl.duoc.bff.reservas;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/bff")
public class BffController {

    private final BackendClient backendClient;

    public BffController(BackendClient backendClient) {
        this.backendClient = backendClient;
    }

    // CONSULTAR EVENTOS DISPONIBLES
    @GetMapping("/eventos")
    public ResponseEntity<byte[]> listarEventos(
            @AuthenticationPrincipal Jwt jwt) {

        return backendClient.get(
                "/api/eventos/disponibles",
                jwt.getTokenValue());
    }

    // CREAR EVENTOS - ADMINISTRADOR
    @PostMapping("/eventos")
    public ResponseEntity<byte[]> crearEvento(
            @RequestBody Map<String, Object> evento,
            @AuthenticationPrincipal Jwt jwt) {

        return backendClient.post(
                "/api/eventos",
                jwt.getTokenValue(),
                evento);
    }

    // GENERAR RESUMEN DE COMPRA
    @GetMapping("/compras/resumen")
    public ResponseEntity<byte[]> resumenCompra(
            @RequestParam Long eventoId,
            @RequestParam Integer cantidadEntradas,
            @AuthenticationPrincipal Jwt jwt) {

        String ruta = UriComponentsBuilder
                .fromPath("/api/compras/resumen")
                .queryParam("eventoId", eventoId)
                .queryParam("cantidadEntradas", cantidadEntradas)
                .build()
                .encode()
                .toUriString();

        return backendClient.get(
                ruta,
                jwt.getTokenValue());
    }

    // CONFIRMAR COMPRA Y PRODUCIR MENSAJE RABBITMQ
    @PostMapping("/compras/confirmar")
    public ResponseEntity<byte[]> confirmarCompra(
            @RequestBody Map<String, Object> compra,
            @AuthenticationPrincipal Jwt jwt) {

        return backendClient.post(
                "/api/compras/confirmar",
                jwt.getTokenValue(),
                compra);
    }

    // CONSUMIR MENSAJE RABBITMQ - ADMINISTRADOR
    @PostMapping("/tickets/consumir")
    public ResponseEntity<byte[]> consumirTicket(
            @AuthenticationPrincipal Jwt jwt) {

        return backendClient.postConsumidor("/api/tickets/consumir",
                jwt.getTokenValue(),
                null);
    }

    // DESCARGAR Y CONSULTAR TICKETS
    @GetMapping("/reservas/descargar")
    public ResponseEntity<byte[]> descargarTicket(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String correo,
            @RequestParam(required = false) String evento,
            @AuthenticationPrincipal Jwt jwt) {

        UriComponentsBuilder builder =
                UriComponentsBuilder.fromPath(
                        "/api/reservas/descargar");

        if (id != null && !id.isBlank()) {
            builder.queryParam("id", id);
        }

        if (correo != null && !correo.isBlank()) {
            builder.queryParam("correo", correo);
        }

        if (evento != null && !evento.isBlank()) {
            builder.queryParam("evento", evento);
        }

        String ruta = builder
                .build()
                .encode()
                .toUriString();

        return backendClient.get(
                ruta,
                jwt.getTokenValue());
    }
}