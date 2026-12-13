package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TicketConsumer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TicketAsincronoService ticketService;
    private final TicketProducer ticketProducer;

    @Value("${rabbitmq.queue.pendientes}")
    private String colaPendientes;

    public TicketConsumer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            TicketAsincronoService ticketService,
            TicketProducer ticketProducer) {

        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.ticketService = ticketService;
        this.ticketProducer = ticketProducer;
    }

    public TicketAsincrono consumirTicket() {

        Object mensaje =
                rabbitTemplate.receiveAndConvert(colaPendientes);

        if (mensaje == null) {
            return null;
        }

        String ticketId = null;

        try {

            TicketAsincrono ticket =
                    objectMapper.readValue(
                            mensaje.toString(),
                            TicketAsincrono.class
                    );

            ticketId = ticket.getId();

            TicketAsincrono guardado =
                    ticketService.guardar(ticket);

            System.out.println(
                    "Ticket almacenado en Oracle: "
                            + guardado.getId()
            );

            return guardado;

        } catch (Exception e) {

            ticketProducer.enviarError(
                    ticketId,
                    e.getMessage()
            );

            throw new IllegalStateException(
                    "Error al procesar el ticket", e
            );
        }
    }
}
