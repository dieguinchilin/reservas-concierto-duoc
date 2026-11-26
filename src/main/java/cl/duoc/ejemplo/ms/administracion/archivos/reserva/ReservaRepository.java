package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;

@Repository
public class ReservaRepository {

    private final ObjectMapper objectMapper;
    private final Path directorio;

    public ReservaRepository(
            ObjectMapper objectMapper,
            @Value("${efs.path}") String efsPath) {

        this.objectMapper = objectMapper;
        this.directorio = Paths.get(efsPath)
                .toAbsolutePath()
                .normalize()
                .resolve("reservas");
    }

    // Obtener ruta segura de una reserva
    private Path obtenerRuta(String id) {

        String idValido = UUID.fromString(id).toString();

        return directorio.resolve(idValido + ".json");
    }

    // Guardar o actualizar una reserva
    public synchronized Reserva guardar(Reserva reserva)
            throws IOException {

        Files.createDirectories(directorio);

        Path archivo = obtenerRuta(reserva.getId());

        objectMapper.writerWithDefaultPrettyPrinter()
                .writeValue(archivo.toFile(), reserva);

        return reserva;
    }

    // Buscar reserva por ID
    public synchronized Optional<Reserva> buscarPorId(String id)
            throws IOException {

        Path archivo = obtenerRuta(id);

        if (!Files.exists(archivo)) {
            return Optional.empty();
        }

        Reserva reserva = objectMapper.readValue(
                archivo.toFile(), Reserva.class);

        return Optional.of(reserva);
    }

    // Listar todas las reservas
    public synchronized List<Reserva> listarTodas()
            throws IOException {

        Files.createDirectories(directorio);

        List<Reserva> reservas = new ArrayList<>();

        try (Stream<Path> archivos = Files.list(directorio)) {

            for (Path archivo : archivos
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".json"))
                    .toList()) {

                Reserva reserva = objectMapper.readValue(
                        archivo.toFile(), Reserva.class);

                reservas.add(reserva);
            }
        }

        return reservas;
    }

    // Buscar reservas por correo del cliente
    public List<Reserva> buscarPorUsuario(String correo)
            throws IOException {

        return listarTodas().stream()
                .filter(r -> r.getCorreoCliente()
                        .equalsIgnoreCase(correo))
                .toList();
    }

    // Buscar reservas por evento
    public List<Reserva> buscarPorEvento(String evento)
            throws IOException {

        return listarTodas().stream()
                .filter(r -> r.getNombreEvento()
                        .equalsIgnoreCase(evento))
                .toList();
    }

    // Eliminar una reserva
    public synchronized boolean eliminar(String id)
            throws IOException {

        return Files.deleteIfExists(obtenerRuta(id));
    }
}
