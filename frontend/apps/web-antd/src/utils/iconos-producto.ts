export const ICONO_PRODUCTO_PREDETERMINADO = 'lucide:package';

export const GRUPOS_ICONOS_PRODUCTO = [
  'Bebidas',
  'Carnes y pescados',
  'Frutas y verduras',
  'Cereales y panadería',
  'Lácteos y postres',
  'Condimentos y aceites',
  'Envases y utensilios',
  'Limpieza',
] as const;

export type GrupoIconoProducto = (typeof GRUPOS_ICONOS_PRODUCTO)[number];

export const ICONOS_PRODUCTO = [
  { grupo: 'Bebidas', icono: 'mdi:bottle-soda-classic-outline', nombre: 'Botella', palabras: 'agua refresco gaseosa bebida' },
  { grupo: 'Bebidas', icono: 'mdi:cup-outline', nombre: 'Vaso', palabras: 'jugo zumo bebida' },
  { grupo: 'Bebidas', icono: 'lucide:coffee', nombre: 'Café', palabras: 'cafe taza caliente' },
  { grupo: 'Bebidas', icono: 'lucide:cup-soda', nombre: 'Refresco con pajita', palabras: 'gaseosa soda sorbete jugo' },
  { grupo: 'Bebidas', icono: 'lucide:glass-water', nombre: 'Agua', palabras: 'vaso bebida hielo' },
  { grupo: 'Bebidas', icono: 'lucide:beer', nombre: 'Cerveza', palabras: 'cerveza lata alcohol' },
  { grupo: 'Bebidas', icono: 'lucide:wine', nombre: 'Vino', palabras: 'copa alcohol' },
  { grupo: 'Bebidas', icono: 'lucide:martini', nombre: 'Cóctel', palabras: 'coctel trago alcohol' },
  { grupo: 'Bebidas', icono: 'lucide:bottle-wine', nombre: 'Botella de vino', palabras: 'vino bebida alcohol' },
  { grupo: 'Bebidas', icono: 'mdi:tea-outline', nombre: 'Té e infusiones', palabras: 'te mate manzanilla caliente' },
  { grupo: 'Carnes y pescados', icono: 'lucide:beef', nombre: 'Carne', palabras: 'res vacuno bistec filete carne' },
  { grupo: 'Carnes y pescados', icono: 'lucide:drumstick', nombre: 'Pollo', palabras: 'ave muslo alita pollo' },
  { grupo: 'Carnes y pescados', icono: 'lucide:fish', nombre: 'Pescado', palabras: 'pez filete atun trucha' },
  { grupo: 'Carnes y pescados', icono: 'lucide:ham', nombre: 'Jamón', palabras: 'jamon cerdo fiambre' },
  { grupo: 'Carnes y pescados', icono: 'lucide:shrimp', nombre: 'Camarones', palabras: 'camaron langostino marisco' },
  { grupo: 'Carnes y pescados', icono: 'lucide:fish-symbol', nombre: 'Pescado entero', palabras: 'pez trucha pescado' },
  { grupo: 'Carnes y pescados', icono: 'mdi:food-turkey', nombre: 'Pavo', palabras: 'ave pavo entero' },
  { grupo: 'Carnes y pescados', icono: 'mdi:sausage', nombre: 'Salchichas', palabras: 'chorizo embutido salchicha' },
  { grupo: 'Frutas y verduras', icono: 'lucide:carrot', nombre: 'Verduras', palabras: 'zanahoria hortaliza verdura' },
  { grupo: 'Frutas y verduras', icono: 'lucide:leaf', nombre: 'Hojas', palabras: 'hierba especia laurel' },
  { grupo: 'Frutas y verduras', icono: 'lucide:apple', nombre: 'Manzana', palabras: 'fruta manzana' },
  { grupo: 'Frutas y verduras', icono: 'lucide:banana', nombre: 'Banana', palabras: 'platano banano fruta' },
  { grupo: 'Frutas y verduras', icono: 'lucide:cherry', nombre: 'Cerezas', palabras: 'cereza fruta' },
  { grupo: 'Frutas y verduras', icono: 'lucide:citrus', nombre: 'Cítricos', palabras: 'limon naranja mandarina lima fruta' },
  { grupo: 'Frutas y verduras', icono: 'lucide:grape', nombre: 'Uvas', palabras: 'uva fruta' },
  { grupo: 'Frutas y verduras', icono: 'lucide:salad', nombre: 'Ensalada', palabras: 'lechuga tomate verdura' },
  { grupo: 'Frutas y verduras', icono: 'lucide:sprout', nombre: 'Brotes', palabras: 'germinado brote vegetal' },
  { grupo: 'Frutas y verduras', icono: 'lucide:leafy-green', nombre: 'Verduras de hoja', palabras: 'acelga espinaca lechuga repollo' },
  { grupo: 'Frutas y verduras', icono: 'mdi:mushroom-outline', nombre: 'Hongos', palabras: 'champinon seta hongo' },
  { grupo: 'Frutas y verduras', icono: 'mdi:fruit-pineapple', nombre: 'Piña', palabras: 'pina fruta' },
  { grupo: 'Cereales y panadería', icono: 'lucide:wheat', nombre: 'Cereales y harinas', palabras: 'trigo harina cereal avena quinua quinoa' },
  { grupo: 'Cereales y panadería', icono: 'lucide:croissant', nombre: 'Croissant', palabras: 'panaderia hojaldre medialuna' },
  { grupo: 'Cereales y panadería', icono: 'lucide:sandwich', nombre: 'Sándwich', palabras: 'sandwich pan bocadillo' },
  { grupo: 'Cereales y panadería', icono: 'lucide:pizza', nombre: 'Pizza', palabras: 'masa pizza' },
  { grupo: 'Cereales y panadería', icono: 'lucide:bean', nombre: 'Legumbres', palabras: 'frijol lenteja poroto garbanzo haba' },
  { grupo: 'Cereales y panadería', icono: 'mdi:rice', nombre: 'Arroz', palabras: 'arroz grano cereal' },
  { grupo: 'Cereales y panadería', icono: 'mdi:pasta', nombre: 'Pastas', palabras: 'fideo tallarin espagueti pasta' },
  { grupo: 'Cereales y panadería', icono: 'mdi:bread-slice-outline', nombre: 'Pan', palabras: 'pan tostada molde panaderia' },
  { grupo: 'Lácteos y postres', icono: 'lucide:milk', nombre: 'Leche', palabras: 'lacteo leche crema yogur' },
  { grupo: 'Lácteos y postres', icono: 'lucide:egg', nombre: 'Huevos', palabras: 'huevo gallina' },
  { grupo: 'Lácteos y postres', icono: 'lucide:egg-fried', nombre: 'Huevo frito', palabras: 'huevo desayuno' },
  { grupo: 'Lácteos y postres', icono: 'lucide:cookie', nombre: 'Galletas', palabras: 'galleta dulce cookie' },
  { grupo: 'Lácteos y postres', icono: 'lucide:ice-cream-bowl', nombre: 'Postres', palabras: 'helado postre crema' },
  { grupo: 'Lácteos y postres', icono: 'lucide:ice-cream-cone', nombre: 'Helado en cono', palabras: 'cono helado barquillo' },
  { grupo: 'Lácteos y postres', icono: 'lucide:cake', nombre: 'Torta', palabras: 'pastel tarta cumpleanos' },
  { grupo: 'Lácteos y postres', icono: 'lucide:cake-slice', nombre: 'Porción de torta', palabras: 'porcion pastel tarta bizcocho' },
  { grupo: 'Lácteos y postres', icono: 'lucide:candy', nombre: 'Dulces', palabras: 'caramelo golosina dulce' },
  { grupo: 'Lácteos y postres', icono: 'lucide:donut', nombre: 'Dona', palabras: 'rosquilla donut postre' },
  { grupo: 'Condimentos y aceites', icono: 'lucide:nut', nombre: 'Frutos secos', palabras: 'nuez almendra castana pistacho' },
  { grupo: 'Condimentos y aceites', icono: 'lucide:droplets', nombre: 'Aceite', palabras: 'aceite grasa vinagre liquido' },
  { grupo: 'Condimentos y aceites', icono: 'mdi:shaker-outline', nombre: 'Sal y condimentos', palabras: 'sal pimienta azucar sazonador especia' },
  { grupo: 'Condimentos y aceites', icono: 'mdi:bottle-tonic-outline', nombre: 'Salsas', palabras: 'salsa aderezo mayonesa mostaza ketchup' },
  { grupo: 'Condimentos y aceites', icono: 'mdi:peanut-outline', nombre: 'Maní', palabras: 'mani cacahuete fruto seco' },
  { grupo: 'Condimentos y aceites', icono: 'mdi:chili-mild', nombre: 'Ají y picantes', palabras: 'aji chile locoto picante paprika' },
  { grupo: 'Envases y utensilios', icono: 'lucide:package', nombre: 'Paquete', palabras: 'paquete empaque bolsa' },
  { grupo: 'Envases y utensilios', icono: 'lucide:boxes', nombre: 'Insumos', palabras: 'cajas almacen lote insumo' },
  { grupo: 'Envases y utensilios', icono: 'lucide:utensils', nombre: 'Plato', palabras: 'cubierto comida plato' },
  { grupo: 'Envases y utensilios', icono: 'lucide:utensils-crossed', nombre: 'Cubiertos', palabras: 'tenedor cuchillo cuchara cubierto' },
  { grupo: 'Envases y utensilios', icono: 'lucide:cooking-pot', nombre: 'Olla', palabras: 'cacerola cocina olla' },
  { grupo: 'Envases y utensilios', icono: 'lucide:soup', nombre: 'Sopa', palabras: 'caldo bol tazon sopa' },
  { grupo: 'Envases y utensilios', icono: 'lucide:chef-hat', nombre: 'Cocina', palabras: 'gorro cocinero preparacion' },
  { grupo: 'Envases y utensilios', icono: 'lucide:container', nombre: 'Recipiente', palabras: 'envase contenedor conservadora' },
  { grupo: 'Envases y utensilios', icono: 'lucide:shopping-bag', nombre: 'Bolsa', palabras: 'bolsa entrega delivery' },
  { grupo: 'Envases y utensilios', icono: 'lucide:box', nombre: 'Caja', palabras: 'caja carton embalaje' },
  { grupo: 'Limpieza', icono: 'lucide:spray-can', nombre: 'Limpiador en spray', palabras: 'aerosol atomizador desinfectante' },
  { grupo: 'Limpieza', icono: 'lucide:brush-cleaning', nombre: 'Cepillo de limpieza', palabras: 'cepillo escobilla limpieza' },
  { grupo: 'Limpieza', icono: 'lucide:soap-dispenser-droplet', nombre: 'Jabón líquido', palabras: 'jabon detergente lavavajillas dispensador' },
  { grupo: 'Limpieza', icono: 'lucide:bubbles', nombre: 'Detergente', palabras: 'espuma jabon detergente lavado' },
  { grupo: 'Limpieza', icono: 'lucide:recycle', nombre: 'Reciclaje', palabras: 'reciclaje residuo separacion' },
  { grupo: 'Limpieza', icono: 'lucide:trash-2', nombre: 'Residuos', palabras: 'basura bolsa desecho' },
  { grupo: 'Limpieza', icono: 'mdi:broom', nombre: 'Escoba', palabras: 'escoba barrer limpieza' },
  { grupo: 'Limpieza', icono: 'mdi:paper-roll-outline', nombre: 'Papel en rollo', palabras: 'papel servilleta toalla higienico' },
] as const;

export function iconoProducto(icono?: null | string) {
  return ICONOS_PRODUCTO.find((opcion) => opcion.icono === icono)?.icono ?? ICONO_PRODUCTO_PREDETERMINADO;
}

function normalizarBusqueda(texto: string) {
  return texto.normalize('NFD').replaceAll(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es').trim();
}

export function filtrarIconosProducto(busqueda = '', grupo: '' | GrupoIconoProducto = '') {
  const terminos = normalizarBusqueda(busqueda).split(/\s+/).filter(Boolean);
  return ICONOS_PRODUCTO.filter((opcion) => {
    if (grupo && opcion.grupo !== grupo) return false;
    const texto = normalizarBusqueda(`${opcion.nombre} ${opcion.grupo} ${opcion.palabras}`);
    return terminos.every((termino) => texto.includes(termino));
  });
}
