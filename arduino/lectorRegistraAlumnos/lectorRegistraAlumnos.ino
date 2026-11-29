/***************************************************
  CETIS 117 - CONTROL DE ASISTENCIA
  ESP32 + R307S + LCD 20x4 I2C + TECLADO 4x4 + LED

  TECLADO:
  A = Registrar huella
  D = Eliminar huella
  C = Cancelar
  # = Confirmar
  * = Borrar ultimo digito

  BORRADO:
  D + ID + # + NIP + #    = elimina una huella
  D + 0000 + # + NIP + #  = elimina todas

  NIP:
  2111

  LED DE EXITO:
  GPIO18

  EL LED SE ENCIENDE 3 SEGUNDOS EN:
  - Entrada registrada
  - Salida registrada
  - Salida autorizada
  - Salida general
  - Huella registrada correctamente
  - Huella eliminada correctamente
  - Todas las huellas eliminadas correctamente

  TIEMPOS:
  - Mensajes informativos: 3 segundos
  - Captura de datos/huella: sin limite
 ****************************************************/

#include <Adafruit_Fingerprint.h>
#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <ArduinoJson.h>
#include <time.h>
#include <Wire.h>
#include <LiquidCrystal_I2C.h>
#include <Keypad.h>
#include <vector>

#include "config.h"
#include "certificado.h"


// ============================================================
// CONFIGURACION GENERAL
// ============================================================

const String NIP_ADMIN = "2111";

const unsigned long DURACION_MENSAJE_MS = 3000;


// ============================================================
// LED DE EXITO
// ============================================================

const int LED_EXITO_PIN = 18;

const unsigned long DURACION_LED_MS = 3000;

bool ledExitoActivo = false;

unsigned long ledExitoDesde = 0;


// ============================================================
// R307S
// ============================================================

Adafruit_Fingerprint finger =
  Adafruit_Fingerprint(&Serial2);


// ============================================================
// LCD
// ============================================================

LiquidCrystal_I2C lcd(0x27, 20, 4);

bool lcdDisponible = false;

bool lcdTemporal = false;

unsigned long lcdDesde = 0;

String ultimaCabecera;


// ============================================================
// CONTROL DE LECTURA
// ============================================================

bool esperarRetiro = false;

unsigned long ultimaLectura = 0;

bool huboLectura = false;

const unsigned long PAUSA_ENTRE_LECTURAS_MS =
  5000;


// ============================================================
// WIFI / PING
// ============================================================

const unsigned long REVISION_WIFI_MS =
  10UL * 60UL * 1000UL;

const unsigned long INTERVALO_PING_MS =
  5UL * 60UL * 1000UL;

unsigned long ultimaRevisionWiFi = 0;

unsigned long ultimoPing = 0;

bool mostrandoSinWiFi = false;


// ============================================================
// TECLADO
// ============================================================

const byte FILAS = 4;

const byte COLUMNAS = 4;


// MAPEO REAL DEL TECLADO
char teclas[FILAS][COLUMNAS] = {

  {'D', 'C', 'B', 'A'},
  {'#', '9', '6', '3'},
  {'0', '8', '5', '2'},
  {'*', '7', '4', '1'}

};


byte pinesFilas[FILAS] = {

  32,
  33,
  25,
  26

};


byte pinesColumnas[COLUMNAS] = {

  27,
  14,
  13,
  12

};


Keypad teclado = Keypad(

  makeKeymap(teclas),

  pinesFilas,

  pinesColumnas,

  FILAS,

  COLUMNAS

);


// ============================================================
// PROTOTIPOS
// ============================================================

void pantallaInicial();

void actualizarCabecera();

void mostrarContadorHuellas();

void modoRegistroTeclado();

void modoEliminarHuella();

void encenderLedExito();

void actualizarLedExito();


// ============================================================
// LED
// ============================================================

void encenderLedExito() {

  digitalWrite(
    LED_EXITO_PIN,
    HIGH
  );

  ledExitoActivo = true;

  ledExitoDesde =
    millis();


  Serial.println(
    "LED DE EXITO ENCENDIDO"
  );

}


// ============================================================
// APAGAR LED AUTOMATICAMENTE
// ============================================================

void actualizarLedExito() {

  if (
    !ledExitoActivo
  ) {

    return;

  }


  if (
    millis() -
    ledExitoDesde >=
    DURACION_LED_MS
  ) {

    digitalWrite(
      LED_EXITO_PIN,
      LOW
    );


    ledExitoActivo =
      false;


    Serial.println(
      "LED DE EXITO APAGADO"
    );

  }

}


// ============================================================
// DIVIDIR TEXTO LCD
// ============================================================

std::vector<String> lineasLcd(
  String texto
) {

  std::vector<String> lineas;

  String linea;

  texto.trim();


  while (
    texto.length()
  ) {

    int espacio =
      texto.indexOf(' ');


    String palabra =
      espacio < 0
      ? texto
      : texto.substring(
          0,
          espacio
        );


    texto =
      espacio < 0
      ? ""
      : texto.substring(
          espacio + 1
        );


    texto.trim();


    if (
      palabra.length() > 20
    ) {

      palabra =
        "[texto extenso]";

    }


    if (
      linea.length() &&
      linea.length() + 1 + palabra.length() > 20
    ) {

      lineas.push_back(
        linea
      );


      linea = "";

    }


    if (
      linea.length()
    ) {

      linea += ' ';

    }


    linea +=
      palabra;

  }


  if (
    linea.length()
  ) {

    lineas.push_back(
      linea
    );

  }


  return lineas;

}


// ============================================================
// CABECERA LCD
// ============================================================

void actualizarCabecera() {

  if (
    !lcdDisponible
  ) {

    return;

  }


  char hora[6] =
    "--:--";


  time_t ahora =
    time(nullptr);


  if (
    ahora >= 1700000000
  ) {

    struct tm local;


    localtime_r(
      &ahora,
      &local
    );


    strftime(
      hora,
      sizeof(hora),
      "%H:%M",
      &local
    );

  }


  String cabecera =
    String("Cetis 117      ") +
    hora;


  if (
    cabecera !=
    ultimaCabecera
  ) {

    lcd.setCursor(
      0,
      0
    );


    lcd.print(
      cabecera
    );


    ultimaCabecera =
      cabecera;

  }

}


// ============================================================
// NORMALIZAR TEXTO
// ============================================================

String textoLcd(
  String texto
) {

  texto.replace("á", "a");
  texto.replace("é", "e");
  texto.replace("í", "i");
  texto.replace("ó", "o");
  texto.replace("ú", "u");
  texto.replace("ñ", "n");

  texto.replace("Á", "A");
  texto.replace("É", "E");
  texto.replace("Í", "I");
  texto.replace("Ó", "O");
  texto.replace("Ú", "U");
  texto.replace("Ñ", "N");

  texto.replace("ü", "u");

  texto.replace("\n", " ");
  texto.replace("\r", " ");


  return texto;

}


// ============================================================
// PRIMER NOMBRE
// ============================================================

String obtenerPrimerNombre(
  String nombreCompleto
) {

  nombreCompleto.trim();


  if (
    nombreCompleto.length() == 0
  ) {

    return "Alumno";

  }


  int espacio =
    nombreCompleto.indexOf(' ');


  if (
    espacio > 0
  ) {

    return nombreCompleto.substring(
      0,
      espacio
    );

  }


  return nombreCompleto;

}


// ============================================================
// PANTALLA
// ============================================================

void pantalla(
  String titulo,
  String mensaje
) {

  if (
    !lcdDisponible
  ) {

    return;

  }


  actualizarCabecera();


  for (
    int fila = 1;
    fila < 4;
    fila++
  ) {

    lcd.setCursor(
      0,
      fila
    );


    lcd.print(
      "                    "
    );

  }


  String texto =
    textoLcd(
      titulo
    );


  if (
    texto.length() &&
    mensaje.length()
  ) {

    texto += ' ';

  }


  texto +=
    textoLcd(
      mensaje
    );


  auto lineas =
    lineasLcd(
      texto
    );


  if (
    lineas.size() > 2
  ) {

    String resumen =
      textoLcd(
        titulo
      );


    if (
      !resumen.length() ||
      resumen.length() > 20
    ) {

      resumen =
        "Consulta el portal";

    }


    lineas = {

      resumen,
      "Solicita soporte"

    };

  }


  for (
    size_t i = 0;
    i < lineas.size();
    i++
  ) {

    lcd.setCursor(
      0,
      i + 2
    );


    lcd.print(
      lineas[i]
    );

  }


  lcdTemporal =
    true;


  lcdDesde =
    millis();

}


// ============================================================
// ESPERAR MENSAJE 3 SEGUNDOS
// ============================================================

bool esperarMensajeCancelable() {

  unsigned long inicio =
    millis();


  while (
    millis() -
    inicio <
    DURACION_MENSAJE_MS
  ) {

    actualizarCabecera();

    actualizarLedExito();


    char tecla =
      teclado.getKey();


    if (
      tecla == 'C'
    ) {

      return false;

    }


    delay(
      20
    );

  }


  return true;

}


// ============================================================
// PANTALLA ID
// ============================================================

void pantallaId(
  String id
) {

  if (
    !lcdDisponible
  ) {

    return;

  }


  actualizarCabecera();


  for (
    int fila = 1;
    fila < 4;
    fila++
  ) {

    lcd.setCursor(
      0,
      fila
    );


    lcd.print(
      "                    "
    );

  }


  lcd.setCursor(
    0,
    2
  );


  lcd.print(
    "ID alumno: "
  );


  lcd.print(
    id
  );


  lcd.setCursor(
    0,
    3
  );


  lcd.print(
    "# OK   C Cancelar"
  );


  lcdTemporal =
    false;

}


// ============================================================
// ENTRADA NUMERICA
// ============================================================

void pantallaEntradaNumerica(
  String titulo,
  String valor,
  bool ocultar
) {

  if (
    !lcdDisponible
  ) {

    return;

  }


  actualizarCabecera();


  for (
    int fila = 1;
    fila < 4;
    fila++
  ) {

    lcd.setCursor(
      0,
      fila
    );


    lcd.print(
      "                    "
    );

  }


  lcd.setCursor(
    0,
    2
  );


  if (
    titulo.length() > 20
  ) {

    titulo =
      titulo.substring(
        0,
        20
      );

  }


  lcd.print(
    titulo
  );


  lcd.setCursor(
    0,
    3
  );


  String mostrar =
    "";


  if (
    ocultar
  ) {

    for (
      int i = 0;
      i < valor.length();
      i++
    ) {

      mostrar += "*";

    }

  }

  else {

    mostrar =
      valor;

  }


  mostrar +=
    " #OK";


  lcd.print(
    mostrar
  );


  lcdTemporal =
    false;

}


// ============================================================
// PANTALLA INICIAL
// ============================================================

void pantallaInicial() {

  if (
    WiFi.status() !=
    WL_CONNECTED
  ) {

    pantalla(
      "No disponible",
      "temporalmente..."
    );


    lcdTemporal =
      false;


    mostrandoSinWiFi =
      true;


    return;

  }


  mostrandoSinWiFi =
    false;


  pantalla(
    "Coloca tu dedo",
    "Registra asistencia"
  );


  lcdTemporal =
    false;

}


// ============================================================
// RESPUESTAS PERSONALIZADAS
// ============================================================

void mostrarRespuestaLcd(
  String resultado,
  String primerNombre
) {

  // ==========================================================
  // ENTRADA REGISTRADA
  // LED SI
  // ==========================================================

  if (
    resultado ==
    "ENTRADA_REGISTRADA"
  ) {

    pantalla(
      "Entrada registrada",
      "Bienvenido " +
      primerNombre
    );


    encenderLedExito();

  }


  // ==========================================================
  // SALIDA NORMAL
  // LED SI
  // ==========================================================

  else if (
    resultado ==
    "SALIDA_REGISTRADA"
  ) {

    pantalla(
      "Salida registrada",
      "Buen regreso " +
      primerNombre
    );


    encenderLedExito();

  }


  // ==========================================================
  // SALIDA AUTORIZADA
  // LED SI
  // ==========================================================

  else if (
    resultado ==
    "SALIDA_AUTORIZADA"
  ) {

    pantalla(
      "Salida autorizada",
      "Buen regreso " +
      primerNombre
    );


    encenderLedExito();

  }


  // ==========================================================
  // SALIDA GENERAL
  // LED SI
  // ==========================================================

  else if (
    resultado ==
    "SALIDA_GENERAL"
  ) {

    pantalla(
      "Salida general",
      primerNombre
    );


    encenderLedExito();

  }


  else if (
    resultado ==
    "REGISTRO_COMPLETADO"
  ) {

    pantalla(
      primerNombre,
      "Salida ya registrada"
    );

  }


  else if (
    resultado ==
    "SUSPENSION_ACTIVA"
  ) {

    pantalla(
      "Entrada bloqueada",
      "Suspension activa"
    );

  }


  else if (
    resultado ==
    "REQUIERE_AUTORIZACION"
  ) {

    pantalla(
      "Salida no permitida",
      primerNombre
    );

  }


  else if (
    resultado ==
    "GRUPO_NO_ENCONTRADO"
  ) {

    pantalla(
      "Grupo no encontrado",
      primerNombre
    );

  }


  else if (
    resultado ==
    "HORARIO_NO_CONFIGURADO"
  ) {

    pantalla(
      "Horario sin definir",
      primerNombre
    );

  }


  else {

    pantalla(
      "Respuesta recibida",
      primerNombre
    );

  }

}


// ============================================================
// WIFI
// ============================================================

bool conectarWiFi() {

  if (
    WiFi.status() ==
    WL_CONNECTED
  ) {

    return true;

  }


  WiFi.begin(
    WIFI_SSID,
    WIFI_PASSWORD
  );


  pantalla(
    "No disponible",
    "temporalmente..."
  );


  unsigned long inicio =
    millis();


  while (
    WiFi.status() != WL_CONNECTED &&
    millis() -
    inicio <
    15000
  ) {

    actualizarLedExito();

    delay(
      100
    );

  }


  if (
    WiFi.status() !=
    WL_CONNECTED
  ) {

    pantallaInicial();


    return false;

  }


  return true;

}


// ============================================================
// PING
// ============================================================

void consumirPing() {

  if (
    WiFi.status() != WL_CONNECTED ||
    time(nullptr) < 1700000000
  ) {

    return;

  }


  WiFiClientSecure cliente;


  cliente.setCACert(
    GOOGLE_ROOT_CA
  );


  cliente.setHandshakeTimeout(
    5
  );


  HTTPClient http;


  http.setConnectTimeout(
    5000
  );


  http.setTimeout(
    5000
  );


  String url =
    ASISTENCIA_URL;


  int api =
    url.indexOf(
      "/api/"
    );


  if (
    api < 0
  ) {

    return;

  }


  url =
    url.substring(
      0,
      api
    ) +
    "/api/ping";


  if (
    !http.begin(
      cliente,
      url
    )
  ) {

    return;

  }


  int codigo =
    http.GET();


  http.end();


  Serial.print(
    "Ping HTTP: "
  );


  Serial.println(
    codigo
  );

}


// ============================================================
// MANTENER CONEXION
// ============================================================

void mantenerConexion() {

  unsigned long ahora =
    millis();


  if (
    ahora -
    ultimaRevisionWiFi >=
    REVISION_WIFI_MS
  ) {

    ultimaRevisionWiFi =
      ahora;


    if (
      WiFi.status() !=
      WL_CONNECTED
    ) {

      conectarWiFi();


      pantallaInicial();

    }

  }


  if (
    WiFi.status() != WL_CONNECTED &&
    !mostrandoSinWiFi
  ) {

    pantallaInicial();

  }


  if (
    WiFi.status() == WL_CONNECTED &&
    mostrandoSinWiFi
  ) {

    pantallaInicial();

  }


  if (
    millis() -
    ultimoPing >=
    INTERVALO_PING_MS
  ) {

    ultimoPing =
      millis();


    consumirPing();

  }

}


// ============================================================
// REGISTRAR ASISTENCIA
// ============================================================

void registrarAsistencia(
  uint16_t fingerprintId
) {

  if (
    !conectarWiFi()
  ) {

    return;

  }


  unsigned long inicio =
    millis();


  while (
    time(nullptr) < 1700000000 &&
    millis() -
    inicio <
    15000
  ) {

    actualizarLedExito();

    delay(
      100
    );

  }


  if (
    time(nullptr) <
    1700000000
  ) {

    pantalla(
      "Error de hora",
      "Asistencia no enviada"
    );


    return;

  }


  WiFiClientSecure cliente;


  cliente.setCACert(
    GOOGLE_ROOT_CA
  );


  cliente.setHandshakeTimeout(
    20
  );


  HTTPClient http;


  http.setConnectTimeout(
    15000
  );


  http.setTimeout(
    60000
  );


  if (
    !http.begin(
      cliente,
      ASISTENCIA_URL
    )
  ) {

    pantalla(
      "Error HTTPS",
      "No se pudo conectar"
    );


    return;

  }


  http.addHeader(
    "Content-Type",
    "application/json"
  );


  String cuerpo =
    "{\"fingerprintId\":" +
    String(
      fingerprintId
    ) +
    "}";


  pantalla(
    "",
    "Verificando alumno..."
  );


  int codigo =
    http.POST(
      cuerpo
    );


  String respuesta =
    codigo > 0
    ? http.getString()
    : "";


  http.end();


  if (
    codigo < 200 ||
    codigo >= 300
  ) {

    pantalla(
      "Error de conexion",
      "Sin confirmacion"
    );


    return;

  }


  JsonDocument datos;


  DeserializationError error =
    deserializeJson(
      datos,
      respuesta
    );


  if (
    error ||
    !datos["resultado"].is<const char*>() ||
    !datos["mensaje"].is<const char*>()
  ) {

    pantalla(
      "Respuesta invalida",
      "Consulta el portal"
    );


    return;

  }


  const char* resultado =
    datos["resultado"];


  // ==========================================================
  // ALUMNO NO REGISTRADO
  // ==========================================================

  if (
    strcmp(
      resultado,
      "ALUMNO_NO_REGISTRADO"
    ) == 0
  ) {

    pantalla(
      "Alumno no registrado",
      "En sistema ID: " +
      String(
        fingerprintId
      )
    );


    return;

  }


  // ==========================================================
  // PRIMER NOMBRE
  // ==========================================================

  String primerNombre =
    "Alumno";


  if (
    datos["nombreAlumno"].is<const char*>()
  ) {

    String nombreCompleto =
      datos["nombreAlumno"].as<const char*>();


    primerNombre =
      obtenerPrimerNombre(
        nombreCompleto
      );

  }


  Serial.print(
    "Resultado: "
  );


  Serial.println(
    resultado
  );


  Serial.print(
    "Nombre: "
  );


  Serial.println(
    primerNombre
  );


  mostrarRespuestaLcd(
    String(
      resultado
    ),
    primerNombre
  );

}


// ============================================================
// CONTADOR HUELLAS
// ============================================================

void mostrarContadorHuellas() {

  finger.getTemplateCount();


  Serial.print(
    "Huellas registradas: "
  );


  Serial.println(
    finger.templateCount
  );

}


// ============================================================
// MENU
// ============================================================

void imprimirMenu() {

  Serial.println();

  Serial.println(
    "A = Registrar huella"
  );

  Serial.println(
    "D = Eliminar huella"
  );

  Serial.println(
    "C = Cancelar"
  );

  Serial.println(
    "# = Confirmar"
  );

  Serial.println(
    "* = Borrar digito"
  );

}


// ============================================================
// CONSULTAR HUELLA
// ============================================================

void verificarHuella() {

  int p =
    finger.getImage();


  if (
    esperarRetiro
  ) {

    if (
      p ==
      FINGERPRINT_NOFINGER
    ) {

      esperarRetiro =
        false;

    }


    return;

  }


  if (
    p !=
    FINGERPRINT_OK
  ) {

    return;

  }


  if (
    huboLectura &&
    millis() -
    ultimaLectura <
    PAUSA_ENTRE_LECTURAS_MS
  ) {

    return;

  }


  esperarRetiro =
    true;


  huboLectura =
    true;


  ultimaLectura =
    millis();


  pantalla(
    "",
    "Verificando alumno..."
  );


  p =
    finger.image2Tz();


  if (
    p !=
    FINGERPRINT_OK
  ) {

    pantalla(
      "Error de lectura",
      "Intenta nuevamente"
    );


    return;

  }


  p =
    finger.fingerFastSearch();


  if (
    p ==
    FINGERPRINT_OK
  ) {

    registrarAsistencia(
      finger.fingerID
    );


    return;

  }


  if (
    p ==
    FINGERPRINT_NOTFOUND
  ) {

    pantalla(
      "Huella desconocida",
      "No registrada"
    );


    return;

  }


  pantalla(
    "Error del lector",
    "Intenta nuevamente"
  );

}


// ============================================================
// PEDIR ID
// ============================================================

int pedirIdTeclado() {

  String idTexto = "";


  pantallaId(
    idTexto
  );


  while (
    true
  ) {

    actualizarCabecera();

    actualizarLedExito();


    char tecla =
      teclado.getKey();


    if (
      !tecla
    ) {

      delay(
        20
      );


      continue;

    }


    if (
      tecla == 'C'
    ) {

      return -1;

    }


    if (
      tecla == '*'
    ) {

      if (
        idTexto.length() > 0
      ) {

        idTexto.remove(
          idTexto.length() - 1
        );

      }


      pantallaId(
        idTexto
      );


      continue;

    }


    if (
      tecla == '#'
    ) {

      if (
        idTexto.length() == 0
      ) {

        continue;

      }


      int id =
        idTexto.toInt();


      if (
        id < 1 ||
        id > 1000
      ) {

        pantalla(
          "ID invalido",
          "Debe ser 1 a 1000"
        );


        delay(
          DURACION_MENSAJE_MS
        );


        idTexto =
          "";


        pantallaId(
          idTexto
        );


        continue;

      }


      return id;

    }


    if (
      tecla >= '0' &&
      tecla <= '9'
    ) {

      if (
        idTexto.length() < 4
      ) {

        idTexto +=
          tecla;


        pantallaId(
          idTexto
        );

      }

    }

  }

}


// ============================================================
// CAPTURAR NUMERO
// ============================================================

bool capturarNumero(
  String titulo,
  String &valor,
  bool ocultar
) {

  valor =
    "";


  pantallaEntradaNumerica(
    titulo,
    valor,
    ocultar
  );


  while (
    true
  ) {

    actualizarCabecera();

    actualizarLedExito();


    char tecla =
      teclado.getKey();


    if (
      !tecla
    ) {

      delay(
        20
      );


      continue;

    }


    if (
      tecla == 'C'
    ) {

      return false;

    }


    if (
      tecla == '*'
    ) {

      if (
        valor.length() > 0
      ) {

        valor.remove(
          valor.length() - 1
        );

      }


      pantallaEntradaNumerica(
        titulo,
        valor,
        ocultar
      );


      continue;

    }


    if (
      tecla == '#'
    ) {

      if (
        valor.length() == 0
      ) {

        continue;

      }


      return true;

    }


    if (
      tecla >= '0' &&
      tecla <= '9'
    ) {

      if (
        valor.length() < 4
      ) {

        valor +=
          tecla;


        pantallaEntradaNumerica(
          titulo,
          valor,
          ocultar
        );

      }

    }

  }

}


// ============================================================
// NIP
// ============================================================

bool solicitarNip() {

  String nip;


  if (
    !capturarNumero(
      "NIP confirmacion:",
      nip,
      true
    )
  ) {

    pantalla(
      "Operacion cancelada",
      "No se borro nada"
    );


    return false;

  }


  if (
    nip !=
    NIP_ADMIN
  ) {

    pantalla(
      "NIP incorrecto",
      "No se borro nada"
    );


    return false;

  }


  return true;

}


// ============================================================
// ESPERAR HUELLA
// ============================================================

int esperarHuella(
  String titulo,
  String mensaje
) {

  pantalla(
    titulo,
    mensaje
  );


  lcdTemporal =
    false;


  while (
    true
  ) {

    actualizarCabecera();

    actualizarLedExito();


    char tecla =
      teclado.getKey();


    if (
      tecla == 'C'
    ) {

      return -1;

    }


    int p =
      finger.getImage();


    if (
      p ==
      FINGERPRINT_OK
    ) {

      return
        FINGERPRINT_OK;

    }


    if (
      p ==
      FINGERPRINT_NOFINGER
    ) {

      delay(
        50
      );


      continue;

    }


    pantalla(
      "Lectura incorrecta",
      "Intenta nuevamente"
    );


    if (
      !esperarMensajeCancelable()
    ) {

      return -1;

    }


    pantalla(
      titulo,
      mensaje
    );


    lcdTemporal =
      false;

  }

}


// ============================================================
// ESPERAR RETIRO
// ============================================================

bool esperarQueRetireDedo(
  String mensaje =
    "Retira el dedo"
) {

  pantalla(
    "",
    mensaje
  );


  lcdTemporal =
    false;


  while (
    true
  ) {

    actualizarCabecera();

    actualizarLedExito();


    char tecla =
      teclado.getKey();


    if (
      tecla == 'C'
    ) {

      return false;

    }


    int p =
      finger.getImage();


    if (
      p ==
      FINGERPRINT_NOFINGER
    ) {

      delay(
        400
      );


      return true;

    }


    delay(
      50
    );

  }

}


// ============================================================
// REGISTRAR HUELLA
// ============================================================

void modoRegistroTeclado() {

  int id =
    pedirIdTeclado();


  if (
    id < 0
  ) {

    pantalla(
      "Registro cancelado",
      "Modo consulta"
    );


    return;

  }


  pantalla(
    "ID confirmado",
    "ID: " +
    String(
      id
    )
  );


  if (
    !esperarMensajeCancelable()
  ) {

    pantalla(
      "Registro cancelado",
      "Modo consulta"
    );


    return;

  }


  while (
    true
  ) {


    // ========================================================
    // HUELLA 1
    // ========================================================

    bool huella1Correcta =
      false;


    while (
      !huella1Correcta
    ) {

      int p =
        esperarHuella(
          "Coloca huella 1",
          "C para cancelar"
        );


      if (
        p < 0
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      p =
        finger.image2Tz(
          1
        );


      if (
        p ==
        FINGERPRINT_OK
      ) {

        huella1Correcta =
          true;


        break;

      }


      pantalla(
        "Huella 1 incorrecta",
        "Intenta nuevamente"
      );


      if (
        !esperarMensajeCancelable()
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      if (
        !esperarQueRetireDedo()
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }

    }


    if (
      !esperarQueRetireDedo(
        "Huella 1 OK Retira"
      )
    ) {

      pantalla(
        "Registro cancelado",
        "Modo consulta"
      );


      return;

    }


    // ========================================================
    // HUELLA 2
    // ========================================================

    int intentosHuella2 =
      0;


    bool modeloCorrecto =
      false;


    while (
      intentosHuella2 < 3 &&
      !modeloCorrecto
    ) {

      intentosHuella2++;


      int p =
        esperarHuella(
          "Coloca huella 2",
          "Intento " +
          String(
            intentosHuella2
          ) +
          " de 3"
        );


      if (
        p < 0
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      p =
        finger.image2Tz(
          2
        );


      if (
        p !=
        FINGERPRINT_OK
      ) {

        pantalla(
          "Huella 2 incorrecta",
          "Intento " +
          String(
            intentosHuella2
          ) +
          " de 3"
        );


        if (
          !esperarMensajeCancelable()
        ) {

          pantalla(
            "Registro cancelado",
            "Modo consulta"
          );


          return;

        }


        if (
          !esperarQueRetireDedo()
        ) {

          pantalla(
            "Registro cancelado",
            "Modo consulta"
          );


          return;

        }


        continue;

      }


      pantalla(
        "Comparando huellas",
        "Espera..."
      );


      int resultadoModelo =
        finger.createModel();


      if (
        resultadoModelo ==
        FINGERPRINT_OK
      ) {

        modeloCorrecto =
          true;


        break;

      }


      pantalla(
        "No coinciden",
        "Intento " +
        String(
          intentosHuella2
        ) +
        " de 3"
      );


      if (
        !esperarMensajeCancelable()
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      if (
        intentosHuella2 < 3
      ) {

        if (
          !esperarQueRetireDedo()
        ) {

          pantalla(
            "Registro cancelado",
            "Modo consulta"
          );


          return;

        }

      }

    }


    // ========================================================
    // 3 FALLAS
    // ========================================================

    if (
      !modeloCorrecto
    ) {

      pantalla(
        "3 intentos fallidos",
        "Repite ambas huellas"
      );


      if (
        !esperarMensajeCancelable()
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      if (
        !esperarQueRetireDedo()
      ) {

        pantalla(
          "Registro cancelado",
          "Modo consulta"
        );


        return;

      }


      continue;

    }


    // ========================================================
    // GUARDAR
    // ========================================================

    pantalla(
      "Huella aceptada",
      "Guardando..."
    );


    int resultadoGuardar =
      finger.storeModel(
        id
      );


    if (
      resultadoGuardar ==
      FINGERPRINT_OK
    ) {

      pantalla(
        "Huella registrada",
        "ID: " +
        String(
          id
        )
      );


      encenderLedExito();


      mostrarContadorHuellas();


      esperarRetiro =
        true;


      return;

    }


    pantalla(
      "Error al guardar",
      "Repite ambas huellas"
    );


    if (
      !esperarMensajeCancelable()
    ) {

      pantalla(
        "Registro cancelado",
        "Modo consulta"
      );


      return;

    }


    if (
      !esperarQueRetireDedo()
    ) {

      pantalla(
        "Registro cancelado",
        "Modo consulta"
      );


      return;

    }

  }

}


// ============================================================
// ELIMINAR HUELLA
// ============================================================

void modoEliminarHuella() {

  String idTexto;


  if (
    !capturarNumero(
      "ID a eliminar:",
      idTexto,
      false
    )
  ) {

    pantalla(
      "Operacion cancelada",
      "Modo consulta"
    );


    return;

  }


  // ==========================================================
  // BORRAR TODAS
  // ==========================================================

  if (
    idTexto ==
    "0000"
  ) {

    if (
      !solicitarNip()
    ) {

      return;

    }


    pantalla(
      "Eliminando todas",
      "Espera..."
    );


    int p =
      finger.emptyDatabase();


    if (
      p ==
      FINGERPRINT_OK
    ) {

      pantalla(
        "Huellas eliminadas",
        "Memoria vacia"
      );


      encenderLedExito();


      mostrarContadorHuellas();

    }

    else {

      pantalla(
        "Error al eliminar",
        "No se completo"
      );

    }


    esperarRetiro =
      true;


    return;

  }


  // ==========================================================
  // VALIDAR ID
  // ==========================================================

  int id =
    idTexto.toInt();


  if (
    id < 1 ||
    id > 1000
  ) {

    pantalla(
      "ID invalido",
      "Debe ser 1 a 1000"
    );


    return;

  }


  // ==========================================================
  // NIP
  // ==========================================================

  if (
    !solicitarNip()
  ) {

    return;

  }


  // ==========================================================
  // BORRAR HUELLA
  // ==========================================================

  pantalla(
    "Eliminando huella",
    "ID: " +
    String(
      id
    )
  );


  int p =
    finger.deleteModel(
      id
    );


  if (
    p ==
    FINGERPRINT_OK
  ) {

    pantalla(
      "Huella eliminada",
      "ID: " +
      String(
        id
      )
    );


    encenderLedExito();


    mostrarContadorHuellas();

  }

  else {

    pantalla(
      "No pudo eliminarse",
      "ID: " +
      String(
        id
      )
    );

  }


  esperarRetiro =
    true;

}


// ============================================================
// SETUP
// ============================================================

void setup() {

  Serial.begin(
    115200
  );


  delay(
    500
  );


  // ==========================================================
  // LED
  // ==========================================================

  pinMode(
    LED_EXITO_PIN,
    OUTPUT
  );


  digitalWrite(
    LED_EXITO_PIN,
    LOW
  );


  // ==========================================================
  // LCD
  // ==========================================================

  Wire.begin(
    21,
    22
  );


  Wire.beginTransmission(
    0x27
  );


  lcdDisponible =
    Wire.endTransmission() ==
    0;


  if (
    lcdDisponible
  ) {

    lcd.init();


    lcd.backlight();


    pantalla(
      "",
      "Iniciando sistema..."
    );

  }


  // ==========================================================
  // R307S
  // ==========================================================

  Serial2.begin(
    57600,
    SERIAL_8N1,
    16,
    17
  );


  if (
    !finger.verifyPassword()
  ) {

    pantalla(
      "Error del lector",
      "Revisa conexiones"
    );


    while (
      true
    ) {

      delay(
        100
      );

    }

  }


  mostrarContadorHuellas();


  // ==========================================================
  // WIFI
  // ==========================================================

  WiFi.mode(
    WIFI_STA
  );


  configTime(
    -6 * 3600,
    0,
    "time.google.com",
    "pool.ntp.org"
  );


  conectarWiFi();


  ultimaRevisionWiFi =
    millis();


  ultimoPing =
    millis();


  imprimirMenu();


  pantallaInicial();

}


// ============================================================
// LOOP
// ============================================================

void loop() {

  // ==========================================================
  // ACTUALIZAR LED
  // ==========================================================

  actualizarLedExito();


  actualizarCabecera();


  mantenerConexion();


  // ==========================================================
  // MENSAJES TEMPORALES 3 SEGUNDOS
  // ==========================================================

  if (
    lcdTemporal &&
    millis() -
    lcdDesde >=
    DURACION_MENSAJE_MS
  ) {

    pantallaInicial();

  }


  char tecla =
    teclado.getKey();


  // ==========================================================
  // A = REGISTRAR HUELLA
  // ==========================================================

  if (
    tecla == 'A' &&
    !lcdTemporal
  ) {

    modoRegistroTeclado();


    esperarRetiro =
      true;


    return;

  }


  // ==========================================================
  // D = ELIMINAR
  // ==========================================================

  if (
    tecla == 'D' &&
    !lcdTemporal
  ) {

    modoEliminarHuella();


    esperarRetiro =
      true;


    return;

  }


  // ==========================================================
  // C = CONSULTA
  // ==========================================================

  if (
    tecla == 'C' &&
    !lcdTemporal
  ) {

    pantallaInicial();

  }


  // ==========================================================
  // CONSULTA NORMAL
  // ==========================================================

  if (
    WiFi.status() ==
      WL_CONNECTED &&
    !lcdTemporal
  ) {

    verificarHuella();

  }


  delay(
    50
  );

}
