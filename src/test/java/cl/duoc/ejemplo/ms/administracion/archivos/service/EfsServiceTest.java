package cl.duoc.ejemplo.ms.administracion.archivos.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class EfsServiceTest {

    @TempDir
    Path directorioTemporal;

    private EfsService servicio;

    @BeforeEach
    void configurar() {

        servicio = new EfsService();

        ReflectionTestUtils.setField(
                servicio,
                "efsPath",
                directorioTemporal.toString());
    }

    @Test
    void debeGuardarTicketPdf() throws IOException {

        byte[] contenido = "Ticket concierto".getBytes();

        File archivo = servicio.guardarTicketPdf(
                "ticket.pdf", contenido);

        assertTrue(archivo.exists());
        assertArrayEquals(contenido,
                Files.readAllBytes(archivo.toPath()));
    }

    @Test
    void debeDescargarTicketPdf() throws IOException {

        byte[] contenido = "Entrada concierto".getBytes();

        servicio.guardarTicketPdf("ticket.pdf", contenido);

        byte[] resultado =
                servicio.descargarTicketPdf("ticket.pdf");

        assertArrayEquals(contenido, resultado);
    }

    @Test
    void debeActualizarTicketPdf() throws IOException {

        servicio.guardarTicketPdf(
                "ticket.pdf", "2 entradas".getBytes());

        servicio.guardarTicketPdf(
                "ticket.pdf", "4 entradas".getBytes());

        assertArrayEquals(
                "4 entradas".getBytes(),
                servicio.descargarTicketPdf("ticket.pdf"));
    }

    @Test
    void debeEliminarTicketPdf() throws IOException {

        servicio.guardarTicketPdf(
                "ticket.pdf", "Entrada".getBytes());

        assertTrue(servicio.eliminarTicketPdf("ticket.pdf"));
        assertFalse(servicio.existeTicket("ticket.pdf"));
    }

    @Test
    void debeRetornarFalseSiNoExisteTicket() throws IOException {

        assertFalse(servicio.existeTicket("inexistente.pdf"));
    }

    @Test
    void debeConfirmarExistenciaDeTicket() throws IOException {

        servicio.guardarTicketPdf(
                "ticket.pdf", "Entrada".getBytes());

        assertTrue(servicio.existeTicket("ticket.pdf"));
    }

    @Test
    void debeRechazarRutaNoPermitida() {

        assertThrows(IOException.class, () ->
                servicio.guardarTicketPdf(
                        "../ticket.pdf",
                        "Entrada".getBytes()));
    }

    @Test
    void debeRechazarDescargaInexistente() {

        assertThrows(IOException.class, () ->
                servicio.descargarTicketPdf("inexistente.pdf"));
    }

    @Test
    void debeRetornarFalseAlEliminarArchivoInexistente()
            throws IOException {

        assertFalse(
                servicio.eliminarTicketPdf("inexistente.pdf"));
    }

    @Test
    void debeGuardarArchivoMultipart() throws IOException {

        byte[] contenido = "Archivo de prueba".getBytes();

        MockMultipartFile multipart = new MockMultipartFile(
                "archivo",
                "prueba.txt",
                "text/plain",
                contenido);

        File archivo = servicio.saveToEfs(
                "documentos/prueba.txt", multipart);

        assertTrue(archivo.exists());

        assertArrayEquals(
                contenido,
                Files.readAllBytes(archivo.toPath()));
    }
}