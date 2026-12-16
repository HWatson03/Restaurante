const correoGmail = /^.+@gmail\.com$/i;
const ciValido = /^[0-9]+(-[0-9]+)*$/;
const nombresValidos = /^\p{L}+( \p{L}+)*$/u;
const telefonoValido = /^[0-9]{8,40}$/;

export function correoEsValido(valor: string): boolean {
  const texto = valor.trim();
  return texto === '' || correoGmail.test(texto);
}

export function apellidosSonValidos(paterno: string, materno: string): boolean {
  return paterno.trim() !== '' || materno.trim() !== '';
}

export function ciEsValido(valor: string): boolean {
  const texto = valor.trim();
  return texto.length <= 30 && ciValido.test(texto);
}

export function nombresSonValidos(valor: string): boolean {
  const texto = valor.trim().replace(/ +/g, ' ');
  return nombresValidos.test(texto);
}

export function telefonoEsValido(valor: string): boolean {
  const texto = valor.trim();
  return texto === '' || telefonoValido.test(texto);
}

export function fechaNacimientoEsValida(valor: string): boolean {
  if (valor.trim() === '') return true;
  const coincidencia = /^(\d{4})-(\d{2})-(\d{2})$/.exec(valor);
  if (!coincidencia) return false;

  const [, anioTexto, mesTexto, diaTexto] = coincidencia;
  const fecha = new Date(
    Date.UTC(Number(anioTexto), Number(mesTexto) - 1, Number(diaTexto)),
  );
  if (
    fecha.getUTCFullYear() !== Number(anioTexto) ||
    fecha.getUTCMonth() !== Number(mesTexto) - 1 ||
    fecha.getUTCDate() !== Number(diaTexto)
  ) {
    return false;
  }

  const hoy = new Date();
  const hoyLocal = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate());
  const anioLimite = hoyLocal.getFullYear() - 90;
  let limite = new Date(
    anioLimite,
    hoyLocal.getMonth(),
    hoyLocal.getDate(),
  );
  if (limite.getMonth() !== hoyLocal.getMonth()) {
    limite = new Date(anioLimite, hoyLocal.getMonth() + 1, 0);
  }
  const fechaLocal = new Date(
    Number(anioTexto),
    Number(mesTexto) - 1,
    Number(diaTexto),
  );
  return fechaLocal <= hoyLocal && fechaLocal >= limite;
}
