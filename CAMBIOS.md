# Cambios respecto al proyecto original

## Servidor
El servidor es tu backend (`CONATACOCH-Backend`), adaptado a tu base `conatacoch_db` y entregado en un zip
aparte. Sus instrucciones están en el `README.md` del backend y las rutas en su `API.md`.
Esta app ya no trae un servidor propio.

## App Android
- **Login de administrador (HU-11)** y **panel de administrador** (`AdminActivity` y `ui/admin/`):
  resumen, conductores (RF001), flota en el mapa y edición del trazado (RF002, HU-10),
  alertas (RF003, HU-13) y reportes con exportación a CSV (RF004, HU-12).
- **Login de conductor corregido:** antes abría el panel aunque el servidor fallara o no hubiera
  conexión. Ahora solo entra si el servidor valida el correo y la contraseña.
- **Acceso con huella corregido:** antes entraba con cualquier huella. Ahora solo desbloquea una
  sesión que ya se inició con correo y contraseña (token guardado cifrado con el Android Keystore)
  y confirma con el servidor que la cuenta sigue activa.
- **Panel del conductor:** envía su ubicación y los asientos libres al servidor (`DriverTracker`),
  recibe las alertas de la central y tiene el botón "Cerrar sesión".
- **Pasajero y conductor** leen el trazado de la ruta desde el servidor (con el trazado fijo como respaldo).
- **WebSocket** con reconexión automática. La dirección del servidor se cambia solo en `ServerConfig.kt`.
- Al editar un conductor ya existente, el RUT no se vuelve a validar si no lo cambias (tu conductor de
  ejemplo tiene un RUT con dígito verificador incorrecto y de otro modo no se podría editar).
- Pruebas unitarias de validaciones en `app/src/test/.../AdminFormatTest.kt`.

## Segunda entrega: buscador de rutas, reserva, ubicación real y pánico
- **Pasajero (`MapActivity`):** el campo "Destino" se reemplazó por un buscador que consulta las rutas de la base
  (por número de línea, calle o comuna). Antes de elegir, el mapa se ve normal. Al elegir una ruta primero aparece
  **qué colectivo tomar (número de línea)** y recién ahí se dibuja la ruta en el mapa, con los colectivos en servicio
  de esa ruta. "Cambiar ruta" devuelve al buscador y limpia el mapa.
- **Reserva con método de pago:** al tocar "Reservar colectivo" se elige **RutPay o Efectivo** y se envía la reserva.
  La pantalla muestra el estado (pendiente, aceptada por un conductor, cancelada) y permite cancelar o dar el viaje por terminado.
  RutPay por ahora solo guarda la elección, no cobra.
- **Ubicación real del teléfono (corregido):** la pantalla del pasajero nunca pedía permiso de ubicación y centraba el mapa
  en un punto fijo de Maipú. Ahora pide el permiso, muestra el punto azul con la posición del teléfono y el botón
  "Mi ubicación" la centra. En un emulador la posición sale de *Extended controls > Location*, no del equipo.
- **Conductor (`DriverActivity`):** botón de **pánico rojo** (SOS). Se mantiene presionado 2 segundos para enviar la alerta
  con la posición actual; con la alerta activa un toque permite cancelarla (falsa alarma) y la app avisa cuando la central la atiende.
  También muestra un aviso cuando llega una reserva de su línea, con botones Aceptar y Ahora no.
- **Administrador (`AdminActivity`):** franja roja con las alertas de pánico activas y un cuadro con los datos del conductor,
  botones para llamar, ver la posición en el mapa y marcarla como atendida. En el alta de conductor, el campo Línea
  debe ser el número de línea de su ruta.
- Pruebas unitarias nuevas de la lógica de rutas y reservas en `app/src/test/.../RutaLogicaTest.kt`.

## Tercera entrega: identidad visual de CONATACOCH
Se aplicó el sistema de diseño que define la solución propuesta: paleta tricolor **verde, blanco y negro**, con el **rojo
reservado para el botón de pánico** (y los mensajes de error).
- **Colores en un solo lugar:** `res/values/colors.xml` (`conatacoch_verde`, `conatacoch_verde_oscuro`, `conatacoch_negro`,
  `conatacoch_panico`, `conatacoch_error`). Para ajustar la paleta basta cambiarlos ahí. El tema ahora es claro a propósito,
  así las pantallas se ven igual con el teléfono en modo oscuro.
- **Se quitó el azul y el rojo decorativo:** rutas, botones, enlaces y la navegación del administrador pasaron a verde. El Push to talk
  activo ya no es rojo (negro con texto verde). Cancelar y Eliminar son neutros.
- **Marca:** el login decía "RutaColectivos"; ahora dice CONATACOCH, con su nombre completo, una marca propia (`ic_marca`) y botones
  ordenados por importancia. Nuevo ícono de la app (aro verde con punto blanco sobre negro). La píldora superior del pasajero muestra
  "CONATACOCH" y, al elegir una ruta, "CONATACOCH · N° 105". El nombre de la app es CONATACOCH.
- **Mapas más limpios** (`res/raw/map_style_conatacoch.json`): sin comercios ni íconos de transporte, colores suaves. La ruta va en
  verde con borde blanco, con salida (A) y llegada (B).
- **Colectivos en el mapa** (`ui/mapa/Marcadores.kt`): círculo negro con aro verde y los **asientos libres en blanco**, la insignia numérica
  de alto contraste que pide el diseño. Se usa en el mapa del pasajero, en el del conductor y en la flota del administrador.
- **Conductor:** la píldora de estado es negra con punto verde. Las tarjetas Seguridad, Historial, Zona activa y Ganancias son
  datos de ejemplo y ahora lo dicen.
- **Pasajero:** las opciones del menú que aún no existen muestran "PRONTO" en lugar de una flecha.
- Texto de los botones principales en negro sobre verde (más legible que blanco sobre verde).

## Cuarta entrega: rutas reales, todo lo que decía "pronto" y revisión completa
- **Servidor y clave de Maps:** `ServerConfig.kt` apunta a `3.224.140.127:3000` y `local.properties` trae `MAPS_API_KEY`
  (ese archivo no se sube a GitHub). Android Studio le agrega solo la línea `sdk.dir` al abrir el proyecto.
- **Logo:** volvió el logo original (la C verde con el colectivo) en el ícono de la app y en la pantalla de inicio de sesión.
- **Recorridos reales:** la app ya no "adivina" la línea con el buscador de direcciones del teléfono (eso dibujaba líneas rectas
  equivocadas). Ahora dibuja el recorrido que calcula el servidor sobre las calles reales (OpenStreetMap), con la latitud y
  longitud de cada calle guardada en la base: ida en verde y regreso punteado. Si el servidor lo está calculando, la app espera
  y lo dibuja apenas está listo. "Ver calles del recorrido" lista las calles en orden y al tocar una la muestra en el mapa.
- **Lupa del buscador:** ahora busca al tocarla (y con la tecla "buscar" del teclado). Con el campo vacío muestra los colectivos
  que pasan cerca de ti. Si escribes un lugar ("Plaza de Maipú") muestra los colectivos que te llevan hasta ahí desde donde estás,
  dónde subirte y dónde bajarte (usa la latitud y longitud de los recorridos).
- **Botón de pánico:** un toque abre una cuenta regresiva de 5 segundos (se puede cancelar o enviar al instante); mantenerlo
  presionado lo envía de inmediato. Antes había que mantenerlo 2 segundos y un toque no hacía nada, y en el emulador el clic del
  mouse no alcanza a ser una pulsación larga. Si no hay señal reintenta solo, y si el servidor es una versión antigua lo dice.
- **Servidor desactualizado:** si el backend de AWS es anterior a esta app, la app avisa una vez y los errores dicen
  "El servidor tiene una versión anterior del backend" en vez de "Ruta no encontrada".
- **Ubicación del emulador:** si la ubicación está fuera de Chile (el emulador parte en California), la app lo dice y explica cómo
  cambiarla en *Extended controls > Location*.
- **Pasajero, menú completo:** Mis viajes (historial real), Métodos de pago (preferido y cuenta RutPay), Seguridad (contacto de
  emergencia, compartir viaje, 133/131/132), Configuración (permisos, estado del servidor, borrar historial), Ayuda y soporte
  (preguntas frecuentes y mensaje a la central) y la campana de avisos (de la central y de tus reservas). La sesión de pasajero
  se guarda en el teléfono para conservar el historial. Al reservar se ve la tarifa de la ruta.
- **Conductor, con datos reales:** ve el recorrido de su línea, los pasajeros esperando (P verde) y las tarjetas muestran datos del
  servidor: Seguridad (estado del pánico, historial de alertas, emergencias), Historial de viajes, Zona activa (dónde hay más
  demanda) y Ganancias (hoy, 7 y 30 días). Menú: Tus viajes, Ganancias, Documentos (licencia y vencimiento, vehículo) y
  Configuración (cambiar contraseña, pantalla encendida, vibrar con reservas). "Push to talk" (que no transmitía audio) pasó a
  ser **Avisos a la central**: seis avisos de un toque (tráfico, desvío, lleno, terminal, problema mecánico, accidente). Las
  burbujas LM/AR/JG y los datos de ejemplo ($486.20, 4.92 estrellas, "12 viajes hoy") se quitaron.
- **Administrador:** Flota permite elegir cualquier ruta, ver su recorrido real, corregirlo a mano, recalcularlo y cambiar su
  tarifa. Alertas permite avisar a los pasajeros y muestra los mensajes recibidos (soporte y avisos de conductores). El resumen
  muestra cuántas rutas tienen recorrido real, reservas del día y mensajes sin leer.
- **Revisión y compilación:** esta vez la app se compiló completa (APK de depuración) y pasaron sus 17 pruebas unitarias
  (`RutaLogicaTest`, `AdminFormatTest`). Se compiló con Android Gradle Plugin 8.13 y SDK 36 en el entorno de preparación porque
  no había acceso a Gradle 9.6; tu proyecto queda con tu configuración original (AGP 9.4.1, SDK 37).

## Quinta entrega: ficha completa, CRUD de autos y auto del día (Evaluación Parcial 3)
Usa el servidor 3.1 (zip "CONATACOCH-Backend-integrado"), que trae los autos y conductores de colectivo del registro del
Ministerio (Excel "Transporte Público - Julio 2026").
- **Administrador, pestaña "Registro"** (antes "Conductores"), con un selector Conductores / Autos:
  - **Conductores:** la ficha pide los datos mínimos del protocolo (dirección, comuna, celular, fono de domicilio y de
    emergencia, correo, fecha de incorporación, línea, estado, clase A2/A3, municipio, obtención y duración de la licencia; el
    vencimiento se calcula solo). El botón "Buscar en el registro del Ministerio" vincula la ficha con el conductor inscrito
    (por nombre o línea) y trae su línea y auto. La lista avisa licencias vencidas o por vencer y fichas incompletas.
  - **Autos (nuevo CRUD):** buscar por patente, marca o modelo y filtrar por línea o por documentos vencidos o faltantes.
    La ficha tiene patente, marca, modelo, año, combustible y capacidad, más permiso de circulación, revisión técnica y SOAP
    con sus vencimientos. Cada auto muestra su patente como placa y una etiqueta Al día, Por vencer, Vencido o Sin documentos.
    Un auto con viajes no se borra: queda dado de baja para conservar el historial.
  - El resumen suma autos registrados, autos en turno, autos con documentos vencidos y licencias vencidas o por vencer.
- **Conductor: "¿Qué auto manejas hoy?"** Al abrir el panel elige con qué auto de su línea sale (en los sindicatos un
  conductor maneja varios autos). Los autos que usa otro conductor o que tienen documentos vencidos no se pueden elegir. Si el
  auto aún no está en la flota puede salir igual. La pantalla muestra la patente y un **código de seguridad de 4 dígitos**;
  tocándola se cambia de auto o se termina el turno.
- **Pasajero:** con la reserva aceptada ve el conductor, el auto (marca y modelo), la patente y el **mismo código de
  seguridad**, que el conductor le dice al llegar. Si el auto no tiene patente en la flota, la app no lo menciona: el
  pasajero se guía por el código. "Compartir mi viaje" incluye el auto y el código.
- **Revisión:** compila (APK de depuración), pasan las 21 pruebas unitarias y el lint no tiene errores.
- **Compatibilidad:** una app anterior sigue funcionando con este servidor (el turno se abre con el auto habitual), pero
  para crear o editar conductores se necesita esta versión, porque el servidor exige la ficha completa.

## Sexta entrega: MongoDB Atlas (base no relacional)
Usa el servidor 3.2. Si el servidor no tiene MongoDB configurado, la app funciona igual que antes.
- **Resumen del administrador:** muestra las dos bases: PostgreSQL (rutas, conductores, autos y reservas) y MongoDB
  (colectivos en vivo, posiciones del historial y rutas en GeoJSON), o avisa si MongoDB no está configurado o no responde.
- **Flota:** al tocar el globo de un colectivo se dibuja en rojo su recorrido de las últimas 8 horas, que el servidor
  guarda en MongoDB (una posición cada 15 segundos).
- El mapa del pasajero, la flota y la búsqueda de rutas cercanas ahora salen de MongoDB en el servidor; para la app
  no cambia nada.
- **Revisión:** compila y pasan las 22 pruebas unitarias.

## Séptima entrega: reservas del conductor y del pasajero (Parte 3)
Usa el servidor 3.3 (súbelo junto con esta app: agrega la migración `db/05_reservas_viaje.sql`, que se aplica sola al iniciar).
- **Aviso de reserva a pantalla completa** (reemplaza el cuadro "Ahora no / Aceptar"): precio en grande, personas y medio de
  pago, calle donde espera y distancia, con un tono y vibración. Tiene 30 segundos con una barra que se acaba; si nadie
  responde, pasa a otro conductor. Rechazar es gris oscuro a la izquierda y Aceptar verde a la derecha. Si hay varias
  reservas dice "1 de 2".
- **Rechazo real:** la reserva rechazada (o sin respuesta) no se le vuelve a ofrecer a ese conductor.
- **Asientos automáticos:** aceptar descuenta los asientos de la reserva en el servidor; cancelar, "No se presentó" y terminar
  los devuelven. El contador del conductor se actualiza solo y el +/- sigue sirviendo para pasajeros que suben en la calle.
  Colores: 4 y 3 verde, 2 y 1 amarillo, 0 rojo con LLENO, en la tarjeta, en el marcador del conductor y en el mapa del
  pasajero. Un conductor sin asientos suficientes no recibe la reserva.
- **Tu pasajero:** franja fija arriba del mapa con la calle, la distancia y tu código, y los botones Cómo llegar (abre Google
  Maps) y Llegué; después Subió o No se presentó, y Terminar viaje (con efectivo pregunta si lo recibiste). Su respuesta
  aparece en grande con vibración. En el mapa tu pasajero es una P verde oscuro más grande.
- **Zona activa corregida:** ahora muestra "Tu pasajero" (lo que aceptaste) además de "Esperando en tu línea". Antes solo
  mostraba reservas pendientes, por eso quedaba vacía después de aceptar.
- **Pasajero:** elige cuántas personas viajan (1 a 4) y ve el total. Cuando el conductor toca Llegué aparece "¡Tu colectivo
  llegó!" a pantalla completa, con tono, el código de seguridad y tres botones: Ya voy, Necesito 2 minutos y Ya no voy. Si
  ningún conductor de la línea puede tomar la reserva, se le avisa en vez de dejarlo esperando.
- **Revisión:** compila, pasan las 25 pruebas unitarias y el lint no tiene errores. El servidor pasa sus 84 pruebas.

## Octava entrega: pagos y cierre de turno (Parte 4)
Usa el servidor 3.4 (agrega la migración `db/06_pagos_cierre_turno.sql`, que se aplica sola al iniciar).
- **Cada peso queda registrado:** el efectivo que el conductor confirma al terminar el viaje se guarda como pago real, igual
  que RutPay. Las ganancias del conductor, el resumen de la central y el reporte suman lo mismo. La base impide que un viaje
  registre dos pagos.
- **Pasajero:** al terminar el viaje ve "Pago confirmado" (RutPay) o "Viaje terminado" con el comprobante: monto, personas,
  medio de pago, conductor y auto, fecha y código de autorización. En Mis viajes, tocar un viaje abre su comprobante.
- **Conductor:** al terminar el turno ve su cierre: total cobrado, viajes, pasajeros, efectivo recibido, RutPay y quienes no
  se presentaron (y avisa si quedó efectivo sin confirmar). Ganancias muestra el efectivo recibido, ya no una estimación.
- **Administrador:** Reportes separa efectivo y RutPay, el CSV incluye el medio de pago y el código, y el botón "Cierres de
  turno del día" muestra lo que hizo cada conductor.
- **Revisión:** compila, pasan las 26 pruebas unitarias y el lint no tiene errores. El servidor pasa sus 84 pruebas.

## Novena entrega: reportes PDF y ajustes de la entrega final
Usa el servidor 3.5 (agrega los reportes PDF; no tiene migraciones nuevas).
- **Reportes en PDF:** en Reportes, el botón "Reportes PDF" muestra cuántas licencias vencen en 30 días, cuántas ya
  vencieron y cuántos autos tienen documentos vencidos, y genera dos PDF con el logo de CONATACOCH: "Conductores con
  licencia de conducir por vencer" y "Vehículos con documentación vencida" (permiso de circulación, revisión técnica y
  SOAP). Cada PDF se puede enviar por correo (Gmail u otra app de correo, con asunto y texto listos), ver o compartir.
- **Sonido opcional:** Configuración del conductor y del pasajero tiene "Sonido en los avisos". Apagado, queda la vibración
  y el aviso en pantalla. La app no usa voz.
- **Comunas desde una lista:** la comuna y el municipio de la licencia del conductor, y las comunas del permiso de circulación
  y de la revisión técnica del auto, se eligen de una lista con buscador de las 52 comunas de la Región Metropolitana.
  Ya no se pueden escribir de formas distintas.
- **Revisión:** compila, pasan las 29 pruebas unitarias. El servidor pasa sus 88 pruebas.

## Décima entrega: reportes de fallos en PDF o Excel y pasajero con cuenta opcional
Usa el servidor 3.6 (agrega la migración `db/07_cuenta_pasajero.sql`, que se aplica sola al iniciar).
- **Reportes de fallos desde el menú de la central:** el Resumen tiene el botón "Reportes de fallos (PDF o Excel)" (también
  en Reportes). Muestra los totales del día y genera cada reporte en PDF o en Excel: licencias por vencer en 30 días y ya
  vencidas, y autos con permiso de circulación, revisión técnica o SOAP vencidos o por vencer. Cada archivo se envía por
  correo, se abre o se comparte.
- **Datos de demostración con fallos:** el servidor trae `npm run demo:fallos`, que crea 12 conductores y 8 autos ficticios
  con licencias y documentos vencidos o por vencer (fechas relativas a hoy) para la presentación, y los borra con `--borrar`.
- **Pasajero de incógnito o con cuenta:** la tarjeta del menú del pasajero muestra "De incógnito" o su nombre. Al tocarla
  puede crear una cuenta para guardar sus viajes (los de ese teléfono pasan a la cuenta), iniciar sesión en otro teléfono,
  volver a incógnito o eliminar su cuenta y sus datos. Sin cuenta, la app no pide nombre, correo ni teléfono.
- **Revisión:** compila, pasan las 30 pruebas unitarias y el lint no tiene errores. El servidor pasa sus 90 pruebas.

## Limitaciones conocidas
- Los recorridos se calculan con los nombres de calles del registro del Ministerio sobre el mapa de OpenStreetMap. Si una calle
  del registro no existe en OpenStreetMap con un nombre parecido, la ruta queda "parcial" y ese tramo se une por el camino más
  corto: el administrador lo puede corregir a mano en Flota.
- La ubicación solo se transmite con el panel del conductor abierto (no hay servicio en segundo plano).
- No hay una pasarela de pago real: RutPay registra el pago con la tarifa de la ruta, sin cobrar a una tarjeta.
- Tarifa nocturna y de festivos: aún no (la tarifa es una por ruta).
- Las pantallas se probaron compilando, no en un teléfono: tamaños y márgenes pueden pedir un retoque al verlas.
