package cl.duoc.consumidor.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String COLA_PRINCIPAL =
            "tickets.pendientes";

    public static final String COLA_ERRORES =
            "tickets.errores";

    public static final String DLX =
            "tickets.dlx";

    // Exchange para mensajes rechazados
    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    // Cola principal durable
    // El DLX se configura mediante una politica RabbitMQ
    @Bean
    public Queue colaPendientes() {
        return QueueBuilder.durable(COLA_PRINCIPAL)
                .build();
    }

    // Cola de mensajes rechazados
    @Bean
    public Queue colaErrores() {
        return QueueBuilder.durable(COLA_ERRORES)
                .build();
    }

    // Vinculacion del exchange con la cola de errores
    @Bean
    public Binding bindingErrores() {
        return BindingBuilder
                .bind(colaErrores())
                .to(deadLetterExchange())
                .with(COLA_ERRORES);
    }
}