package cl.duoc.consumidor.repository;

import cl.duoc.consumidor.entity.TicketAsincrono;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TicketAsincronoRepository
        extends JpaRepository<TicketAsincrono, String> {
}