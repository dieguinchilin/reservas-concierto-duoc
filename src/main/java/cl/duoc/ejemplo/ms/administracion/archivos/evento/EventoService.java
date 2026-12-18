package cl.duoc.ejemplo.ms.administracion.archivos.evento;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

@Service
public class EventoService {

    private final EventoRepository repository;

    public EventoService(EventoRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Evento guardar(Evento evento) {

        if (evento.getNombre() == null ||
                evento.getNombre().isBlank() ||
                evento.getNombre().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre del evento no es válido");
        }

        if (evento.getFecha() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha del evento es obligatoria");
        }

        if (evento.getPrecio() == null ||
                evento.getPrecio().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El precio debe ser mayor que cero");
        }

        evento.setId(null);

        if (evento.getDisponible() == null) {
            evento.setDisponible(true);
        }

        return repository.save(evento);
    }

    @Transactional(readOnly = true)
    public List<Evento> listarTodos() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Evento> listarDisponibles() {
        return repository.findByDisponibleTrue();
    }

    @Transactional(readOnly = true)
    public Evento buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Evento no encontrado"));
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularTotal(Long id, int cantidad) {

        if (cantidad <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cantidad de entradas debe ser mayor que cero");
        }

        Evento evento = buscarPorId(id);

        if (!Boolean.TRUE.equals(evento.getDisponible())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El evento no está disponible");
        }

        return evento.getPrecio()
                .multiply(BigDecimal.valueOf(cantidad));
    }
}
