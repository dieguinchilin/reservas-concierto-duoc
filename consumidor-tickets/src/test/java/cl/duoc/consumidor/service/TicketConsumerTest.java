package cl.duoc.consumidor.service;

import cl.duoc.consumidor.entity.TicketAsincrono;
import cl.duoc.consumidor.repository.TicketAsincronoRepository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Envelope;
import com.rabbitmq.client.GetResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.core.ChannelCallback;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class TicketConsumerTest {

    private RabbitTemplate rabbitTemplate;
    private ObjectMapper objectMapper;
    private TicketAsincronoRepository repository;
    private Channel channel;
    private TicketConsumer consumer;

    private byte[] cuerpo;

    @BeforeEach
    void configurar() throws Exception {

        rabbitTemplate = mock(RabbitTemplate.class);
        objectMapper = mock(ObjectMapper.class);
        repository = mock(TicketAsincronoRepository.class);
        channel = mock(Channel.class);

        consumer = new TicketConsumer(
                rabbitTemplate,
                objectMapper,
                repository);

        cuerpo = "{}".getBytes(StandardCharsets.UTF_8);

        when(rabbitTemplate.execute(
                any(ChannelCallback.class)))
                .thenAnswer(invocation -> {

                    ChannelCallback<?> callback =
                            invocation.getArgument(0);

                    return callback.doInRabbit(channel);
                });
    }

    private TicketAsincrono crearTicketValido() {

        TicketAsincrono ticket = new TicketAsincrono();

        ticket.setId("ticket-prueba-001");
        ticket.setNombreCliente("Diego Covarrubias");
        ticket.setCorreoCliente("cliente@correo.cl");
        ticket.setNombreEvento("Concierto de Rock 2026");
        ticket.setCantidadEntradas(3);
        ticket.setFechaReserva(LocalDateTime.now());
        ticket.setEstado("PENDIENTE");
        ticket.setRutaS3(
                "s3://bucket-pruebas/tickets/ticket-prueba.pdf");

        return ticket;
    }

    private void prepararMensaje() throws Exception {

        GetResponse mensaje = mock(GetResponse.class);
        Envelope envelope = mock(Envelope.class);

        when(envelope.getDeliveryTag()).thenReturn(1L);

        when(mensaje.getEnvelope()).thenReturn(envelope);
        when(mensaje.getBody()).thenReturn(cuerpo);

        when(channel.basicGet(
                "tickets.pendientes", false))
                .thenReturn(mensaje);
    }

    // PRUEBA 1: TICKET VALIDO Y ACK
    @Test
    void debeProcesarTicketValidoYConfirmarAck()
            throws Exception {

        prepararMensaje();

        TicketAsincrono ticket = crearTicketValido();

        when(objectMapper.readValue(
                cuerpo, TicketAsincrono.class))
                .thenReturn(ticket);

        when(repository.saveAndFlush(ticket))
                .thenReturn(ticket);

        TicketAsincrono resultado =
                consumer.consumirTicket();

        assertNotNull(resultado);
        assertEquals("PROCESADO", resultado.getEstado());
        assertEquals(ticket.getId(), resultado.getId());

        var orden = inOrder(repository, channel);

        orden.verify(repository).saveAndFlush(ticket);
        orden.verify(channel).basicAck(1L, false);

        verify(channel, never()).basicNack(
                anyLong(), anyBoolean(), anyBoolean());
    }

    // PRUEBA 2: TICKET INVALIDO Y NACK
    @Test
    void debeRechazarTicketInvalido()
            throws Exception {

        prepararMensaje();

        TicketAsincrono ticket = crearTicketValido();

        ticket.setCantidadEntradas(0);

        when(objectMapper.readValue(
                cuerpo, TicketAsincrono.class))
                .thenReturn(ticket);

        assertThrows(
                IllegalStateException.class,
                () -> consumer.consumirTicket());

        verify(channel).basicNack(1L, false, false);

        verify(channel, never()).basicAck(
                anyLong(), anyBoolean());

        verifyNoInteractions(repository);
    }

    // PRUEBA 3: ERROR DE ORACLE Y NACK
    @Test
    void debeRechazarTicketSiFallaOracle()
            throws Exception {

        prepararMensaje();

        TicketAsincrono ticket = crearTicketValido();

        when(objectMapper.readValue(
                cuerpo, TicketAsincrono.class))
                .thenReturn(ticket);

        when(repository.saveAndFlush(ticket))
                .thenThrow(new RuntimeException(
                        "Error simulado de Oracle"));

        assertThrows(
                IllegalStateException.class,
                () -> consumer.consumirTicket());

        verify(repository).saveAndFlush(ticket);

        verify(channel).basicNack(1L, false, false);

        verify(channel, never()).basicAck(
                anyLong(), anyBoolean());
    }

    // PRUEBA 4: COLA VACIA
    @Test
    void debeResponderCorrectamenteSiLaColaEstaVacia()
            throws Exception {

        when(channel.basicGet(
                "tickets.pendientes", false))
                .thenReturn(null);

        TicketAsincrono resultado =
                consumer.consumirTicket();

        assertNull(resultado);

        verify(channel).basicGet(
                "tickets.pendientes", false);

        verify(channel, never()).basicAck(
                anyLong(), anyBoolean());

        verify(channel, never()).basicNack(
                anyLong(), anyBoolean(), anyBoolean());

        verifyNoInteractions(repository, objectMapper);
    }
}