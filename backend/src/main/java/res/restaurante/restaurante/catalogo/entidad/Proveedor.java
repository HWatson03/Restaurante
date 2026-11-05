package res.restaurante.restaurante.catalogo.entidad;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name = "proveedores") @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Proveedor extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_proveedor") private Long idProveedor;
    @Column(name = "id_sucursal", nullable = false) private Long idSucursal;
    @Column(nullable = false, length = 140) private String nombre;
    @Column(length = 160) private String contacto;
    @Column(length = 40) private String telefono;
    @Column(length = 500) private String notas;
    @Column(nullable = false) private boolean activo = true;
    public Proveedor(Long idSucursal, String nombre, String contacto, String telefono, String notas) {
        this.idSucursal = idSucursal; this.nombre = nombre; this.contacto = contacto; this.telefono = telefono; this.notas = notas;
    }
    public void actualizar(String nombre, String contacto, String telefono, String notas) {
        this.nombre = nombre; this.contacto = contacto; this.telefono = telefono; this.notas = notas;
    }
    public void archivar() { activo = false; }
}
