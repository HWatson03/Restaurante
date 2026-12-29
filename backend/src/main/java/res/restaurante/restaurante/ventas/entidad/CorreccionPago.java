package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Table(name="correcciones_pago") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class CorreccionPago {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_correccion_pago") private Long idCorreccionPago;
    @Column(name="id_venta") private Long idVenta;
    @Column(name="id_sucursal") private Long idSucursal;
    @Column(name="id_usuario") private Long idUsuario;
    @Column(name="metodo_anterior") private String metodoAnterior;
    @Column(name="metodo") private String metodo;
    @Column(name="efectivo_recibido",precision=18,scale=2) private BigDecimal efectivoRecibido;
    @Column(name="motivo") private String motivo;
    @Column(name="clave_idempotencia") private String claveIdempotencia;
    @Column(name="huella") private String huella;

    @Generated(event = EventType.INSERT)
    @Column(name = "fecha_creacion", nullable = false, insertable = false, updatable = false)
    private Instant fechaCreacion;

    public CorreccionPago(Venta venta, Long actor, String anterior, String nuevo, BigDecimal recibido,
                          String motivo, String clave, String huella) {
        idVenta=venta.getIdVenta();
        idSucursal=venta.getIdSucursal();
        idUsuario=actor;
        metodoAnterior=anterior;
        metodo=nuevo;
        efectivoRecibido=recibido;
        this.motivo=motivo;
        claveIdempotencia=clave;
        this.huella=huella;
    }
}
