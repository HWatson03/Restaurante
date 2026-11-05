package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "unidades_medida") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UnidadMedida extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_unidad_medida") private Long idUnidadMedida;
    @Column(name = "id_sucursal", nullable = false) private Long idSucursal;
    @Column(nullable = false, length = 80) private String nombre;
    @Column(nullable = false, length = 16) private String simbolo;
    @Column(nullable = false, length = 20) private String tipo;
    @Column(nullable = false) private int escala = 3;
    @Column(nullable = false) private boolean activa = true;
    public UnidadMedida(Long idSucursal, String nombre, String simbolo, String tipo, int escala) {
        this.idSucursal = idSucursal; this.nombre = nombre; this.simbolo = simbolo; this.tipo = tipo; this.escala = escala;
    }
    public void actualizar(String nombre, String simbolo, String tipo, int escala) {
        this.nombre = nombre; this.simbolo = simbolo; this.tipo = tipo; this.escala = escala;
    }
    public void archivar() { activa = false; }
}
