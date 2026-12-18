package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TicketProducer {

    private static final Logger log =
            LoggerFactory.getLogger(TicketProducer.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Value("${rabbitmq.queue.pendientes}")
    private String colaPendientes;

    public TicketProducer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {

        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void enviarTicket(TicketAsincrono ticket) {

        try {

            byte[] contenido =
                    objectMapper.writeValueAsBytes(ticket);

            Message mensaje = MessageBuilder
                    .withBody(contenido)
                    .setContentType(
                            MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setDeliveryMode(
                            MessageDeliveryMode.PERSISTENT)
                    .setMessageId(ticket.getId())
                    .build();

            rabbitTemplate.send(
                    "", colaPendientes, mensaje);

            log.info(
                    "Ticket enviado a cola de pendientes: {}",
                    ticket.getId());

        } catch (Exception e) {

            log.error(
                    "Error al publicar ticket en RabbitMQ",
                    e);

            throw new IllegalStateException(
                    "Error al enviar ticket a RabbitMQ", e);
        }
    }
}