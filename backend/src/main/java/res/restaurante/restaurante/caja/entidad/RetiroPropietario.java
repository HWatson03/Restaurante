package res.restaurante.restaurante.caja.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "retiros_propietario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RetiroPropietario extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_retiro_propietario")
    private Long idRetiroPropietario;
    @Column(name = "id_custodia_efectivo", nullable = false)
    private Long idCustodiaEfectivo;
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal monto;
    @Column(nullable = false, length = 160)
    private String referencia;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;
    public RetiroPropietario(Long custody, BigDecimal amount, String reference, String key) {
        idCustodiaEfectivo = custody;
        monto = amount;
        referencia = reference;
        idempotencyKey = key;
    }
}
