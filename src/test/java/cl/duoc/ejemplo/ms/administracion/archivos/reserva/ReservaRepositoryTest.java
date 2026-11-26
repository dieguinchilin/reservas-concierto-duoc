package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.ObjectMapper;

class ReservaRepositoryTest {

    @TempDir
    Path directorioTemporal;

    private ReservaRepository repository;

    @BeforeEach
    void configurar() {

        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();

        repository = new ReservaRepository(
                mapper,
                directorioTemporal.toString());
    }

    @Test
    void debeGuardarReserva() throws IOException {

        Reserva reserva = crearReserva();

        Reserva resultado = repository.guardar(reserva);

        assertEquals(reserva.getId(), resultado.getId());

        assertTrue(Files.exists(
                directorioTemporal
                        .resolve("reservas")
                        .resolve(reserva.getId() + ".json")));
    }

    @Test
    void debeBuscarReservaPorId() throws IOException {

        Reserva reserva = crearReserva();

        repository.guardar(reserva);

        Optional<Reserva> resultado =
                repository.buscarPorId(reserva.getId());

        assertTrue(resultado.isPresent());

        assertEquals(
                reserva.getId(),
                resultado.get().getId());

        assertEquals(
                reserva.getCorreoCliente(),
                resultado.get().getCorreoCliente());
    }

    @Test
    void debeRetornarVacioSiNoExiste() throws IOException {

        Optional<Reserva> resultado =
                repository.buscarPorId(
                        UUID.randomUUID().toString());

        assertTrue(resultado.isEmpty());
    }

    @Test
    void debeListarTodasLasReservas() throws IOException {

        repository.guardar(crearReserva());
        repository.guardar(crearReserva());

        List<Reserva> resultado =
                repository.listarTodas();

        assertEquals(2, resultado.size());
    }

    @Test
    void debeListarDirectorioVacio() throws IOException {

        assertTrue(repository.listarTodas().isEmpty());
    }

    @Test
    void debeBuscarPorUsuario() throws IOException {

        repository.guardar(crearReserva());

        repository.guardar(new Reserva(
                "Maria Lopez",
                "maria@correo.cl",
                "Concierto de Rock 2026",
                2));

        List<Reserva> resultado =
                repository.buscarPorUsuario(
                        "JUAN@CORREO.CL");

        assertEquals(1, resultado.size());

        assertEquals(
                "juan@correo.cl",
                resultado.get(0).getCorreoCliente());
    }

    @Test
    void debeRetornarVacioParaUsuarioInexistente()
            throws IOException {

        repository.guardar(crearReserva());

        assertTrue(repository.buscarPorUsuario(
                "otro@correo.cl").isEmpty());
    }

    @Test
    void debeBuscarPorEvento() throws IOException {

        repository.guardar(crearReserva());

        repository.guardar(new Reserva(
                "Maria Lopez",
                "maria@correo.cl",
                "Festival de Jazz",
                2));

        List<Reserva> resultado =
                repository.buscarPorEvento(
                        "CONCIERTO DE ROCK 2026");

        assertEquals(1, resultado.size());

        assertEquals(
                "Concierto de Rock 2026",
                resultado.get(0).getNombreEvento());
    }

    @Test
    void debeRetornarVacioParaEventoInexistente()
            throws IOException {

        repository.guardar(crearReserva());

        assertTrue(repository.buscarPorEvento(
                "Evento inexistente").isEmpty());
    }

    @Test
    void debeEliminarReserva() throws IOException {

        Reserva reserva = crearReserva();

        repository.guardar(reserva);

        assertTrue(repository.eliminar(reserva.getId()));

        assertTrue(repository.buscarPorId(
                reserva.getId()).isEmpty());
    }

    @Test
    void debeRetornarFalseAlEliminarInexistente()
            throws IOException {

        assertFalse(repository.eliminar(
                UUID.randomUUID().toString()));
    }

    @Test
    void debeRechazarIdInvalido() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.buscarPorId("id-invalido"));
    }

    @Test
    void debeRechazarRutaNoPermitida() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.buscarPorId("../archivo"));
    }

    @Test
    void debeIgnorarArchivosQueNoSeanJson()
            throws IOException {

        repository.guardar(crearReserva());

        Path carpeta = directorioTemporal
                .resolve("reservas");

        Files.writeString(
                carpeta.resolve("archivo.txt"),
                "Archivo de prueba");

        Files.createDirectories(
                carpeta.resolve("subcarpeta.json"));

        assertEquals(
                1,
                repository.listarTodas().size());
    }

    @Test
    void debeActualizarReservaExistente()
            throws IOException {

        Reserva reserva = crearReserva();

        repository.guardar(reserva);
        repository.guardar(reserva);

        assertEquals(
                1,
                repository.listarTodas().size());

        assertTrue(repository.buscarPorId(
                reserva.getId()).isPresent());
    }

    private Reserva crearReserva() {

        return new Reserva(
                "Juan Perez",
                "juan@correo.cl",
                "Concierto de Rock 2026",
                4);
    }
}