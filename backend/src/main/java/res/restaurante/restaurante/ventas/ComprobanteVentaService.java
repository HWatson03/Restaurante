package res.restaurante.restaurante.ventas;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;

import static res.restaurante.restaurante.ventas.VentaDto.*;

/** Genera el comprobante interno imprimible en texto plano de una venta confirmada. */
@Service
public class ComprobanteVentaService {
    public byte[] generarTexto(Venta sale) {
        StringBuilder receipt = new StringBuilder("COMPROBANTE INTERNO DE VENTA\n")
                .append("Cliente: ")
                .append(sale.nombreReferencia() == null || sale.nombreReferencia().isBlank()
                        ? "........................"
                        : sale.nombreReferencia())
                .append("\n")
                .append(sale.paraLlevar() ? "PARA LLEVAR" : sale.canal())
                .append(" · PAGADO\n")
                .append("Venta: ").append(sale.idVenta())
                .append("\nOrden: ").append(sale.numeroOrden())
                .append("\nFecha: ").append(sale.fechaOperativa())
                .append("\nTotal: Bs ").append(sale.importeTotal())
                .append("\n\nDETALLE\n");

        for (Linea item : sale.lineas()) {
            receipt.append(item.cantidad().stripTrailingZeros().toPlainString())
                    .append(" x ").append(item.producto())
                    .append(" — ").append(item.variante())
                    .append(" = ").append(item.importeTotal())
                    .append("\n");
        }

        receipt.append("\nPAGOS\n");
        for (Pago payment : sale.pagos()) {
            receipt.append(payment.metodo()).append(": ").append(payment.monto()).append("\n");
        }

        if (sale.efectivoRecibido() != null) {
            receipt.append("Efectivo recibido: Bs ").append(sale.efectivoRecibido())
                    .append("\nCambio: Bs ").append(sale.cambio())
                    .append("\n");
        }

        return receipt.toString().getBytes(StandardCharsets.UTF_8);
    }
}
