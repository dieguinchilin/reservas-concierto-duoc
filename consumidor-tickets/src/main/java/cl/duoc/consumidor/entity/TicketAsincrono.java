package cl.duoc.consumidor.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "TICKETS_ASINCRONOS")
public class TicketAsincrono {

    @Id
    @Column(name = "ID")
    private String id;

    @Column(name = "NOMBRE_CLIENTE")
    private String nombreCliente;

    @Column(name = "CORREO_CLIENTE")
    private String correoCliente;

    @Column(name = "NOMBRE_EVENTO")
    private String nombreEvento;

    @Column(name = "CANTIDAD_ENTRADAS")
    private Integer cantidadEntradas;

    @Column(name = "FECHA_RESERVA")
    private LocalDateTime fechaReserva;

    @Column(name = "ESTADO")
    private String estado;

    @Column(name = "RUTA_S3")
    private String rutaS3;

    public TicketAsincrono() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNombreCliente() {
        return nombreCliente;
    }

    public void setNombreCliente(String nombreCliente) {
        this.nombreCliente = nombreCliente;
    }

    public String getCorreoCliente() {
        return correoCliente;
    }

    public void setCorreoCliente(String correoCliente) {
        this.correoCliente = correoCliente;
    }

    public String getNombreEvento() {
        return nombreEvento;
    }

    public void setNombreEvento(String nombreEvento) {
        this.nombreEvento = nombreEvento;
    }

    public Integer getCantidadEntradas() {
        return cantidadEntradas;
    }

    public void setCantidadEntradas(Integer cantidadEntradas) {
        this.cantidadEntradas = cantidadEntradas;
    }

    public LocalDateTime getFechaReserva() {
        return fechaReserva;
    }

    public void setFechaReserva(LocalDateTime fechaReserva) {
        this.fechaReserva = fechaReserva;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getRutaS3() {
        return rutaS3;
    }

    public void setRutaS3(String rutaS3) {
        this.rutaS3 = rutaS3;
    }
}