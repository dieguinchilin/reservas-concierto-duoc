package cl.duoc.consumidor.controller;

import cl.duoc.consumidor.entity.TicketAsincrono;
import cl.duoc.consumidor.service.TicketConsumer;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketConsumerController {

    private final TicketConsumer ticketConsumer;

    public TicketConsumerController(
            TicketConsumer ticketConsumer) {

        this.ticketConsumer = ticketConsumer;
    }

    @PostMapping("/consumir")
    public ResponseEntity<?> consumirTicket() {

        TicketAsincrono ticket =
                ticketConsumer.consumirTicket();

        if (ticket == null) {

            return ResponseEntity.ok(
                    Map.of(
                        "mensaje",
                        "No existen tickets pendientes"
                    )
            );
        }

        return ResponseEntity.ok(ticket);
    }
}