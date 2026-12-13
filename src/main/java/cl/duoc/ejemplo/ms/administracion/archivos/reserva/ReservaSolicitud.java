package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

public record ReservaSolicitud(
        String nombreCliente,
        String correoCliente,
        String nombreEvento,
        int cantidadEntradas
) {
}