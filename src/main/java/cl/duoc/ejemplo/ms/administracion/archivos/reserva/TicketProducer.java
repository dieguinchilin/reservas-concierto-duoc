package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class TicketProducer {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Value("${rabbitmq.queue.pendientes}")
    private String colaPendientes;

    @Value("${rabbitmq.queue.errores}")
    private String colaErrores;

    public TicketProducer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {

        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    // ENVIAR TICKET A LA COLA DE PENDIENTES

    public void enviarTicket(TicketAsincrono ticket) {

        try {

            String mensaje =
                    objectMapper.writeValueAsString(ticket);

            rabbitTemplate.convertAndSend(
                    "", colaPendientes, mensaje);

            System.out.println(
                    "Ticket enviado a RabbitMQ: "
                            + ticket.getId());

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Error al enviar ticket a RabbitMQ", e);
        }
    }

    // ENVIAR MENSAJE A LA COLA DE ERRORES

    public void enviarError(String ticketId, String error) {

        try {

            Map<String, Object> datos = new HashMap<>();

            datos.put("ticketId", ticketId);
            datos.put("error", error);
            datos.put("fecha", LocalDateTime.now().toString());
            datos.put("estado", "ERROR");

            String mensaje =
                    objectMapper.writeValueAsString(datos);

            rabbitTemplate.convertAndSend(
                    "", colaErrores, mensaje);

            System.out.println(
                    "Mensaje enviado a la cola de errores: "
                            + ticketId);

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Error al publicar mensaje de error", e);
        }
    }
}