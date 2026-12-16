export function paginasSiguientes(pagina: number, totalPaginas: number): number[] {
  return Array.from(
    { length: Math.max(0, totalPaginas - pagina - 1) },
    (_, indice) => pagina + indice + 1,
  );
}
