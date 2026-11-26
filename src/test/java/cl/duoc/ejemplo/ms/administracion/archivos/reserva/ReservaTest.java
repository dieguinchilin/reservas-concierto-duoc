package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ReservaTest {

    @Test
    void debeCrearReservaCorrectamente() {

        Reserva reserva = new Reserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                2);

        assertNotNull(reserva.getId());
        assertEquals("Juan Perez", reserva.getNombreCliente());
        assertEquals("juan@correo.cl", reserva.getCorreoCliente());
        assertEquals("Concierto de Rock 2026", reserva.getNombreEvento());
        assertEquals(2, reserva.getCantidadEntradas());
    }

    @Test
    void debeModificarReservaCorrectamente() {

        Reserva reserva = new Reserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                2);

        reserva.actualizarReserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                4);

        assertEquals(4, reserva.getCantidadEntradas());
    }
}