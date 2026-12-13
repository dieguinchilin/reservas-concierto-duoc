package cl.duoc.ejemplo.ms.administracion.archivos.reserva;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "TICKETS_ASINCRONOS")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketAsincrono {

    @Id
    @Column(name = "ID")
    private String id;

    @Column(name = "NOMBRE_CLIENTE", nullable = false, length = 150)
    private String nombreCliente;

    @Column(name = "CORREO_CLIENTE", nullable = false, length = 150)
    private String correoCliente;

    @Column(name = "NOMBRE_EVENTO", nullable = false, length = 200)
    private String nombreEvento;

    @Column(name = "CANTIDAD_ENTRADAS", nullable = false)
    private Integer cantidadEntradas;

    @Column(name = "FECHA_RESERVA")
    private LocalDateTime fechaReserva;

    @Column(name = "ESTADO", length = 30)
    private String estado = "PROCESADO";

    @Column(name = "RUTA_S3", length = 1000)
    private String rutaS3;

    @PrePersist
    public void antesDeGuardar() {

        if (fechaReserva == null) {
            fechaReserva = LocalDateTime.now();
        }

        if (estado == null) {
            estado = "PROCESADO";
        }
    }
}
