package cl.duoc.ejemplo.ms.administracion.archivos.evento;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoService service;

    public EventoController(EventoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Evento> crear(
            @RequestBody Evento evento) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(service.guardar(evento));
    }

    @GetMapping
    public ResponseEntity<List<Evento>> listar() {
        return ResponseEntity.ok(service.listarTodos());
    }

    @GetMapping("/disponibles")
    public ResponseEntity<List<Evento>> disponibles() {
        return ResponseEntity.ok(service.listarDisponibles());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Evento> buscar(
            @PathVariable Long id) {

        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @GetMapping("/{id}/resumen")
    public ResponseEntity<Map<String, Object>> resumen(
            @PathVariable Long id,
            @RequestParam int cantidad) {

        Evento evento = service.buscarPorId(id);

        BigDecimal total = service.calcularTotal(id, cantidad);

        return ResponseEntity.ok(Map.of(
                "eventoId", evento.getId(),
                "nombreEvento", evento.getNombre(),
                "fechaEvento", evento.getFecha(),
                "cantidadEntradas", cantidad,
                "precioUnitario", evento.getPrecio(),
                "precioTotal", total
        ));
    }
}