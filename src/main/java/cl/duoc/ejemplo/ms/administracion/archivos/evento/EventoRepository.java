package cl.duoc.ejemplo.ms.administracion.archivos.evento;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventoRepository extends JpaRepository<Evento, Long> {

    List<Evento> findByDisponibleTrue();

    List<Evento> findByNombreContainingIgnoreCase(String nombre);
}
