package cl.duoc.consumidor.service;

import cl.duoc.consumidor.entity.TicketAsincrono;
import cl.duoc.consumidor.repository.TicketAsincronoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.GetResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class TicketConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(TicketConsumer.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TicketAsincronoRepository repository;

    public TicketConsumer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            TicketAsincronoRepository repository) {

        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.repository = repository;
    }

    public TicketAsincrono consumirTicket() {

        return rabbitTemplate.execute(channel -> {

            GetResponse mensaje = channel.basicGet(
                    "tickets.pendientes", false);

            if (mensaje == null) {
                log.info("No existen tickets pendientes");
                return null;
            }

            long deliveryTag =
                    mensaje.getEnvelope().getDeliveryTag();

            TicketAsincrono guardado;

            try {

                TicketAsincrono ticket =
                        objectMapper.readValue(
                                mensaje.getBody(),
                                TicketAsincrono.class);

                validarTicket(ticket);

                ticket.setEstado("PROCESADO");

                guardado = repository.saveAndFlush(ticket);

            } catch (Exception e) {

                channel.basicNack(
                        deliveryTag, false, false);

                log.error(
                        "NACK enviado. RabbitMQ deriva el mensaje a la DLQ",
                        e);

                throw new IllegalStateException(
                        "Ticket rechazado y enviado a la DLQ",
                        e);
            }

            channel.basicAck(deliveryTag, false);

            log.info(
                    "ACK confirmado. Ticket guardado en Oracle: {}",
                    guardado.getId());

            return guardado;
        });
    }

    private void validarTicket(TicketAsincrono ticket) {

        if (ticket == null
                || ticket.getId() == null
                || ticket.getId().isBlank()
                || ticket.getNombreCliente() == null
                || ticket.getNombreCliente().isBlank()
                || ticket.getCorreoCliente() == null
                || ticket.getCorreoCliente().isBlank()
                || ticket.getNombreEvento() == null
                || ticket.getNombreEvento().isBlank()
                || ticket.getCantidadEntradas() == null
                || ticket.getCantidadEntradas() <= 0
                || ticket.getFechaReserva() == null
                || ticket.getRutaS3() == null
                || ticket.getRutaS3().isBlank()) {

            throw new IllegalArgumentException(
                    "El ticket contiene datos invalidos");
        }
    }
}