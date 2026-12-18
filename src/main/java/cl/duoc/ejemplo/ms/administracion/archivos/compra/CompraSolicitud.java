package cl.duoc.ejemplo.ms.administracion.archivos.compra;

public record CompraSolicitud(
        Long eventoId,
        String nombreCliente,
        String correoCliente,
        Integer cantidadEntradas
) {
}
