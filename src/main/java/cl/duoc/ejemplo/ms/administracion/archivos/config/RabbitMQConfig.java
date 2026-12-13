package cl.duoc.ejemplo.ms.administracion.archivos.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${rabbitmq.queue.pendientes}")
    private String colaPendientes;

    @Value("${rabbitmq.queue.errores}")
    private String colaErrores;

    // Cola 1: tickets pendientes
    @Bean
    public Queue ticketsPendientesQueue() {
        return QueueBuilder.durable(colaPendientes)
                .build();
    }

    // Cola 2: tickets con errores
    @Bean
    public Queue ticketsErroresQueue() {
        return QueueBuilder.durable(colaErrores)
                .build();
    }

    // Conversion de mensajes a formato JSON
    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}