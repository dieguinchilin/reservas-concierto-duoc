
package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TicketAsincronoService {

    private final TicketAsincronoRepository repository;

    public TicketAsincronoService(
            TicketAsincronoRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public TicketAsincrono guardar(TicketAsincrono ticket) {

        if (ticket.getId() == null || ticket.getId().isBlank()) {
            ticket.setId(UUID.randomUUID().toString());
        }

        ticket.setEstado("PROCESADO");

        return repository.saveAndFlush(ticket);
    }

    @Transactional(readOnly = true)
    public List<TicketAsincrono> listarTodos() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<TicketAsincrono> buscarPorId(String id) {
        return repository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<TicketAsincrono> buscarPorCorreo(String correo) {
        return repository.findByCorreoCliente(correo);
    }

    @Transactional(readOnly = true)
    public List<TicketAsincrono> buscarPorEvento(String evento) {
        return repository.findByNombreEvento(evento);
    }

    @Transactional
    public void eliminar(String id) {
        repository.deleteById(id);
    }
}