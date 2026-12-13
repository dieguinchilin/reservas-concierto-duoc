
package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketAsincronoRepository
        extends JpaRepository<TicketAsincrono, String> {

    List<TicketAsincrono> findByCorreoCliente(String correoCliente);

    List<TicketAsincrono> findByNombreEvento(String nombreEvento);

    List<TicketAsincrono> findByEstado(String estado);

}
