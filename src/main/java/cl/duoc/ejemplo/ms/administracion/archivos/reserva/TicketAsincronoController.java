package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketAsincronoController {

    private final TicketAsincronoService ticketService;

    public TicketAsincronoController(
            TicketAsincronoService ticketService) {

        this.ticketService = ticketService;
    }

    // Listar todos los tickets
    @GetMapping
    public ResponseEntity<List<TicketAsincrono>> listar() {

        return ResponseEntity.ok(
                ticketService.listarTodos()
        );
    }

    // Buscar ticket por ID
    @GetMapping("/{id}")
    public ResponseEntity<TicketAsincrono> buscarPorId(
            @PathVariable String id) {

        return ticketService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    // Buscar tickets por cliente
    @GetMapping("/cliente")
    public ResponseEntity<List<TicketAsincrono>> buscarCliente(
            @RequestParam String correo) {

        return ResponseEntity.ok(
                ticketService.buscarPorCorreo(correo)
        );
    }

    // Buscar tickets por evento
    @GetMapping("/evento")
    public ResponseEntity<List<TicketAsincrono>> buscarEvento(
            @RequestParam String nombre) {

        return ResponseEntity.ok(
                ticketService.buscarPorEvento(nombre)
        );
    }
}