package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="consumos_internos") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class ConsumoInterno extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_consumo_interno") private Long idConsumoInterno;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_usuario",nullable=false) private Long idUsuario;
    @Column(nullable=false,length=16) private String tipo;
    @Column(length=120) private String beneficiario;
    @Column(nullable=false,length=240) private String motivo;
    @Column(name="id_producto",nullable=false) private Long idProducto;
    @Column(name="id_variante_producto") private Long idVarianteProducto;
    @Column(name="id_receta_version") private Long idRecetaVersion;
    @Column(nullable=false,precision=18,scale=6) private BigDecimal cantidad;
    @Column(nullable=false,length=160) private String referencia;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(name="huella_contenido",nullable=false,length=64) private String huellaContenido;
    @Column(name="fecha_consumo",nullable=false) private Instant fechaConsumo;
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public ConsumoInterno(Long branch,Long session,Long user,String type,String beneficiary,String reason,Long product,
                          Long variant,Long recipe,BigDecimal quantity,String reference,String key,String fingerprint) {
        idSucursal=branch;idSesionCaja=session;idUsuario=user;tipo=type;beneficiario=beneficiary;motivo=reason;
        idProducto=product;idVarianteProducto=variant;idRecetaVersion=recipe;cantidad=quantity;referencia=reference;
        claveIdempotencia=key;huellaContenido=fingerprint;fechaConsumo=Instant.now();
    }
}
