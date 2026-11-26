package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import static org.junit.jupiter.api.Assertions.*;

class TicketPdfServiceTest {

    @Test
    void debeGenerarPdfCorrectamente() throws Exception {

        TicketPdfService servicio = new TicketPdfService();

        Reserva reserva = new Reserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                2);

        byte[] pdf = servicio.generarTicket(reserva);

        assertNotNull(pdf);
        assertTrue(pdf.length > 0);

        try (PDDocument documento = Loader.loadPDF(pdf)) {
            assertTrue(documento.getNumberOfPages() > 0);
        }
    }

    @Test
    void debeContenerDatosDeReserva() throws Exception {

        TicketPdfService servicio = new TicketPdfService();

        Reserva reserva = new Reserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                4);

        byte[] pdf = servicio.generarTicket(reserva);

        try (PDDocument documento = Loader.loadPDF(pdf)) {

            String texto = new PDFTextStripper()
                    .getText(documento);

            assertTrue(texto.contains("Juan Perez"));
            assertTrue(texto.contains("juan@correo.cl"));
            assertTrue(texto.contains("Concierto de Rock 2026"));
            assertTrue(texto.contains(reserva.getId()));
        }
    }
}