package cl.duoc.ejemplo.ms.administracion.archivos.compra;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CompraRespuesta(
        String reservaId,
        Long eventoId,
        String nombreEvento,
        LocalDateTime fechaEvento,
        String nombreCliente,
        String correoCliente,
        Integer cantidadEntradas,
        BigDecimal precioUnitario,
        BigDecimal precioTotal,
        String estado
) {
}