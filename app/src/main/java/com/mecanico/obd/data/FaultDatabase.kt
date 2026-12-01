package com.mecanico.obd.data

enum class Gravedad(val etiqueta: String) {
    BAJA("Gravedad baja"),
    MEDIA("Gravedad media"),
    ALTA("Gravedad alta")
}

/** dificultad: 1 = fácil (sin experiencia), 2 = media (herramientas básicas), 3 = difícil (taller recomendado) */
data class Paso(val texto: String, val herramientas: String = "", val dificultad: Int = 1)

data class Falla(
    val codigo: String,
    val titulo: String,
    val gravedad: Gravedad,
    val puedeManejar: String,
    val causas: List<String>,
    val pasos: List<Paso>,
    val generico: Boolean = false
)

object FaultDatabase {

    private val mapa: Map<String, Falla> by lazy {
        val lista = mutableListOf<Falla>()
        lista.addAll(principales())
        for (n in 1..12) lista.add(cilindro(n))
        lista.add(sensorO2("P0131", "Sensor de oxígeno: voltaje bajo (banco 1, sensor 1)"))
        lista.add(sensorO2("P0133", "Sensor de oxígeno: respuesta lenta (banco 1, sensor 1)"))
        lista.add(sensorO2("P0135", "Calentador del sensor de oxígeno (banco 1, sensor 1)"))
        lista.add(sensorO2("P0137", "Sensor de oxígeno: voltaje bajo (banco 1, sensor 2)"))
        lista.add(sensorO2("P0141", "Calentador del sensor de oxígeno (banco 1, sensor 2)"))
        lista.add(sensorO2("P0155", "Calentador del sensor de oxígeno (banco 2, sensor 1)"))
        lista.add(sensorO2("P0161", "Calentador del sensor de oxígeno (banco 2, sensor 2)"))
        lista.associateBy { it.codigo }
    }

    /** Siempre devuelve una ficha: si el código no está en la base, genera una guía general según su familia. */
    fun buscar(codigoOriginal: String): Falla {
        val codigo = codigoOriginal.trim().uppercase()
        return mapa[codigo] ?: generica(codigo)
    }

    // ------------------------------------------------------------------
    // Fallas más comunes
    // ------------------------------------------------------------------

    private fun principales(): List<Falla> = listOf(

        Falla(
            codigo = "P0171",
            titulo = "Mezcla pobre (banco 1): entra más aire del que debería",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar con cuidado, pero no lo dejes mucho tiempo: una mezcla pobre calienta el motor y puede dañar el catalizador.",
            causas = listOf(
                "Fuga de vacío: manguera rota o suelta, empaque del múltiple de admisión",
                "Sensor MAF (flujo de aire) sucio",
                "Filtro de combustible tapado o bomba de gasolina débil",
                "Inyectores sucios",
                "Sensor de oxígeno desgastado"
            ),
            pasos = listOf(
                Paso("Con el motor encendido revisa las mangueras de vacío y las conexiones del múltiple de admisión: busca grietas, mangueras sueltas o resecas y escucha si hay silbidos.", "Linterna", 1),
                Paso("Revisa que el tubo de aire entre el filtro y el motor esté bien apretado y sin roturas. Revisa el filtro de aire.", "Destornillador", 1),
                Paso("Limpia el sensor MAF con limpiador especial para MAF (nunca toques el elemento con los dedos ni con un trapo). Déjalo secar antes de armar.", "Limpiador de MAF, destornillador", 1),
                Paso("En la pestaña En vivo mira el ajuste de combustible largo: si sube más de +10 % en ralentí y baja al acelerar, es fuga de vacío. Si sube más al acelerar, falta combustible (filtro o bomba).", "Esta app", 1),
                Paso("Cambia el filtro de combustible si ya pasó su intervalo y mide la presión con un manómetro. Si falla, la bomba o el regulador necesitan revisión.", "Manómetro de combustible, llaves", 3),
                Paso("Después de reparar: borra el código, maneja 20 a 30 minutos y vuelve a leer para verificar que no regrese.", "Esta app", 1)
            )
        ),

        Falla(
            codigo = "P0174",
            titulo = "Mezcla pobre (banco 2): entra más aire del que debería",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar con cuidado a corto plazo; no lo dejes mucho tiempo.",
            causas = listOf(
                "Fuga de vacío o empaque de admisión",
                "Sensor MAF sucio",
                "Filtro de combustible tapado o bomba débil",
                "Inyectores del banco 2 sucios"
            ),
            pasos = listOf(
                Paso("Este código aparece en motores V6/V8. Si salen P0171 y P0174 juntos, el problema es común a ambos bancos: casi siempre el sensor MAF o una fuga de vacío grande.", "", 1),
                Paso("Revisa mangueras de vacío, la manguera del PCV y las conexiones del múltiple.", "Linterna", 1),
                Paso("Limpia el sensor MAF con limpiador de MAF.", "Limpiador de MAF, destornillador", 1),
                Paso("Revisa presión y filtro de combustible.", "Manómetro de combustible", 3),
                Paso("Borra el código y verifica después de manejar un rato.", "Esta app", 1)
            )
        ),

        Falla(
            codigo = "P0172",
            titulo = "Mezcla rica (banco 1): demasiado combustible",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar a corto plazo, pero gastarás más gasolina y puedes dañar el catalizador y ensuciar las bujías.",
            causas = listOf(
                "Filtro de aire muy sucio",
                "Sensor MAF sucio o dañado",
                "Inyector que gotea",
                "Regulador de presión de combustible dañado",
                "Sensor de oxígeno desgastado",
                "Termostato pegado abierto (el motor nunca calienta)"
            ),
            pasos = listOf(
                Paso("Revisa el filtro de aire: si está negro y tapado, cámbialo.", "Destornillador", 1),
                Paso("Limpia el sensor MAF con limpiador de MAF.", "Limpiador de MAF", 1),
                Paso("En En vivo revisa la temperatura del refrigerante: si no pasa de 70 °C después de 10 minutos manejando, cambia el termostato.", "Esta app", 1),
                Paso("Si hay olor fuerte a gasolina en el escape o humo negro, hay que revisar inyectores y presión de combustible en el taller.", "Manómetro de combustible", 3),
                Paso("Borra el código y verifica después de manejar.", "Esta app", 1)
            )
        ),

        Falla(
            codigo = "P0300",
            titulo = "Fallas de encendido aleatorias o en varios cilindros",
            gravedad = Gravedad.ALTA,
            puedeManejar = "Si la luz Check Engine PARPADEA, detente: seguir manejando puede destruir el catalizador (reparación cara). Si está fija y el carro anda bien, puedes ir al taller manejando suave.",
            causas = listOf(
                "Bujías gastadas o sucias",
                "Bobinas o cables de bujía en mal estado",
                "Fuga de vacío",
                "Combustible de mala calidad o filtro tapado",
                "Problema de compresión (más grave)"
            ),
            pasos = listOf(
                Paso("Revisa cuántos kilómetros llevan las bujías. Si pasan de 40 000 km (níquel) o 100 000 km (iridio), cámbialas todas juntas.", "Llave de bujías, extensión, torquímetro", 2),
                Paso("Revisa bobinas y cables: busca grietas, marcas de chispa o humedad.", "Linterna", 1),
                Paso("Busca fugas de vacío (silbidos, mangueras sueltas).", "Linterna", 1),
                Paso("Llena con gasolina de buena calidad y cambia el filtro de combustible si ya toca.", "", 2),
                Paso("Si persiste, pide una prueba de compresión en el taller.", "Compresómetro", 3)
            )
        ),

        Falla(
            codigo = "P0420",
            titulo = "Eficiencia del catalizador baja (banco 1)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Normalmente puedes seguir manejando. No suele afectar el rendimiento al principio, pero no lo ignores por años.",
            causas = listOf(
                "Sensor de oxígeno trasero desgastado (muy común y barato)",
                "Fuga en el escape antes del sensor trasero",
                "Catalizador gastado o tapado",
                "Fallas de encendido o mezcla mal que dañaron el catalizador"
            ),
            pasos = listOf(
                Paso("Antes de gastar en el catalizador, mira si hay otros códigos (encendido, mezcla, sensores). Si los hay, repáralos primero.", "Esta app", 1),
                Paso("Busca fugas en el escape antes del catalizador: sonido de soplido al acelerar o hollín en las juntas.", "Linterna", 1),
                Paso("Revisa que el carro no queme aceite (humo azul). El aceite contamina el catalizador.", "", 1),
                Paso("Cambia el sensor de oxígeno trasero (después del catalizador). Es mucho más barato que el catalizador y suele resolverlo.", "Llave para sensor O2", 2),
                Paso("Si vuelve el código, el catalizador está agotado y hay que cambiarlo.", "Taller", 3)
            )
        ),

        Falla(
            codigo = "P0430",
            titulo = "Eficiencia del catalizador baja (banco 2)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Normalmente puedes seguir manejando.",
            causas = listOf(
                "Sensor de oxígeno trasero del banco 2 desgastado",
                "Fuga de escape",
                "Catalizador del banco 2 agotado"
            ),
            pasos = listOf(
                Paso("Sigue los mismos pasos que P0420, pero en el lado del banco 2.", "", 2),
                Paso("Descarta otros códigos de encendido o mezcla primero.", "Esta app", 1),
                Paso("Cambia primero el sensor de oxígeno trasero; si no se resuelve, el catalizador.", "Llave para sensor O2", 2)
            )
        ),

        Falla(
            codigo = "P0440",
            titulo = "Falla en el sistema de control de vapores de gasolina (EVAP)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar. No afecta el motor, solo las emisiones.",
            causas = listOf("Tapa de gasolina mal cerrada o con el sello roto", "Mangueras EVAP agrietadas", "Válvula de purga o de ventilación dañada"),
            pasos = evapPasos()
        ),
        Falla(
            codigo = "P0442",
            titulo = "Fuga pequeña en el sistema de vapores de gasolina (EVAP)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar. No afecta el motor, solo las emisiones.",
            causas = listOf("Tapa de gasolina floja o con el sello gastado (la causa más común)", "Manguera EVAP agrietada", "Válvula de purga que no cierra bien"),
            pasos = evapPasos()
        ),
        Falla(
            codigo = "P0455",
            titulo = "Fuga grande en el sistema de vapores de gasolina (EVAP)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar. Si hueles gasolina fuerte, revísalo pronto.",
            causas = listOf("Tapa de gasolina suelta o faltante", "Manguera EVAP desconectada o rota", "Canister dañado"),
            pasos = evapPasos()
        ),
        Falla(
            codigo = "P0456",
            titulo = "Fuga muy pequeña en el sistema de vapores de gasolina (EVAP)",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar.",
            causas = listOf("Sello de la tapa de gasolina", "Microfuga en una manguera o válvula EVAP"),
            pasos = evapPasos()
        ),

        Falla(
            codigo = "P0128",
            titulo = "Temperatura del refrigerante por debajo de la normal",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar. El motor tardará en calentar y gastará más gasolina.",
            causas = listOf("Termostato pegado abierto (lo más común)", "Sensor de temperatura del refrigerante defectuoso", "Nivel bajo de refrigerante"),
            pasos = listOf(
                Paso("Con el motor frío, revisa el nivel de refrigerante en el depósito (nunca abras el radiador caliente).", "", 1),
                Paso("En En vivo mira la temperatura del refrigerante: debe llegar a 85–95 °C en unos 10 minutos. Si se queda abajo de 70 °C, el termostato está pegado abierto.", "Esta app", 1),
                Paso("Cambia el termostato junto con su empaque y rellena con refrigerante del tipo correcto, purgando el aire del sistema.", "Llaves, refrigerante, recipiente", 2),
                Paso("Si la temperatura sube normal pero el código vuelve, cambia el sensor de temperatura.", "Llave de dado", 2)
            )
        ),

        Falla(
            codigo = "P0101",
            titulo = "Sensor de flujo de aire (MAF): señal fuera de rango",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar, pero puede jalonear o gastar más.",
            causas = listOf("Sensor MAF sucio", "Filtro de aire tapado o mal puesto", "Fuga de aire después del sensor", "Conector o cableado del MAF dañado"),
            pasos = mafPasos()
        ),
        Falla(
            codigo = "P0102",
            titulo = "Sensor de flujo de aire (MAF): señal baja",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar con cuidado.",
            causas = listOf("Sensor MAF sucio", "Conector flojo o con sulfato", "Cableado cortado"),
            pasos = mafPasos()
        ),
        Falla(
            codigo = "P0103",
            titulo = "Sensor de flujo de aire (MAF): señal alta",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar con cuidado.",
            causas = listOf("Sensor MAF defectuoso", "Cableado en corto", "Fuga o filtro mal instalado"),
            pasos = mafPasos()
        ),

        Falla(
            codigo = "P0113",
            titulo = "Sensor de temperatura del aire de admisión: señal alta",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar.",
            causas = listOf("Conector flojo", "Sensor dañado", "Cable cortado"),
            pasos = listOf(
                Paso("Desconecta y vuelve a conectar el sensor (está en el tubo de admisión o dentro del MAF). Revisa que los pines no estén sulfatados.", "Limpiador de contactos", 1),
                Paso("Compara en En vivo la temperatura del aire de admisión con la del ambiente con el motor frío: deben ser parecidas.", "Esta app", 1),
                Paso("Si no coincide, cambia el sensor.", "Destornillador", 2)
            )
        ),

        Falla(
            codigo = "P0117",
            titulo = "Sensor de temperatura del refrigerante: señal baja",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Con cuidado: la computadora puede dar mala mezcla y no encender el ventilador a tiempo. Vigila la temperatura real.",
            causas = listOf("Sensor defectuoso", "Cable o conector dañado", "Humedad en el conector"),
            pasos = tempRefrigPasos()
        ),
        Falla(
            codigo = "P0118",
            titulo = "Sensor de temperatura del refrigerante: señal alta",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Con cuidado: vigila la temperatura real del motor porque la computadora puede no mandar el ventilador.",
            causas = listOf("Sensor defectuoso", "Cable cortado o conector flojo"),
            pasos = tempRefrigPasos()
        ),

        Falla(
            codigo = "P0335",
            titulo = "Sensor de posición del cigüeñal: circuito con falla",
            gravedad = Gravedad.ALTA,
            puedeManejar = "El carro puede apagarse sin aviso y no volver a encender. Evita manejar en carretera hasta repararlo.",
            causas = listOf("Sensor del cigüeñal dañado", "Conector flojo o con aceite", "Cableado dañado", "Rueda fónica dañada (raro)"),
            pasos = listOf(
                Paso("Síntoma típico: el motor gira pero no enciende y el tacómetro no se mueve al arrancar.", "", 1),
                Paso("Revisa el conector del sensor (cerca de la polea del cigüeñal o la caja de cambios): limpia contactos y revisa que no tenga aceite.", "Limpiador de contactos", 2),
                Paso("Revisa el cable por quemaduras o roces con el escape.", "Linterna", 1),
                Paso("Cambia el sensor. Es una pieza relativamente barata, pero pide la correcta para tu motor.", "Llaves, torquímetro", 2)
            )
        ),
        Falla(
            codigo = "P0340",
            titulo = "Sensor del árbol de levas: circuito con falla",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puede arrancar mal o apagarse. Manéjalo con cuidado cerca de casa o al taller.",
            causas = listOf("Sensor de levas dañado", "Conector flojo o con aceite", "Cableado dañado", "Cadena o correa de tiempo estirada (si hay otros códigos de sincronización)"),
            pasos = listOf(
                Paso("Revisa el conector del sensor, limpia contactos y busca fugas de aceite.", "Limpiador de contactos", 2),
                Paso("Revisa el cable por roces o quemaduras.", "Linterna", 1),
                Paso("Cambia el sensor.", "Llaves, torquímetro", 2),
                Paso("Si aparece junto con P0016 o P0011, pide revisar la cadena/correa de tiempo en el taller.", "Taller", 3)
            )
        ),

        Falla(
            codigo = "P0505",
            titulo = "Control del ralentí con falla",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar, aunque el ralentí puede estar inestable o apagarse al detenerte.",
            causas = listOf("Cuerpo de aceleración sucio", "Válvula IAC o motor del acelerador defectuoso", "Fuga de vacío"),
            pasos = ralentiPasos()
        ),
        Falla(
            codigo = "P0507",
            titulo = "Ralentí más alto de lo normal",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar.",
            causas = listOf("Fuga de vacío", "Cuerpo de aceleración sucio", "Válvula IAC pegada"),
            pasos = ralentiPasos()
        ),

        Falla(
            codigo = "P0500",
            titulo = "Sensor de velocidad del vehículo: falla",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes manejar, pero el velocímetro, el ABS y los cambios automáticos pueden fallar.",
            causas = listOf("Sensor de velocidad dañado", "Conector flojo o con agua", "Cableado dañado", "Sensor ABS de rueda defectuoso"),
            pasos = listOf(
                Paso("Revisa si el velocímetro funciona. Si no, revisa el conector del sensor en la caja de cambios.", "Linterna", 2),
                Paso("Revisa los sensores de las ruedas (ABS) por suciedad o cables rotos.", "Linterna", 2),
                Paso("Cambia el sensor de velocidad.", "Llaves", 2)
            )
        ),

        Falla(
            codigo = "P0562",
            titulo = "Voltaje del sistema eléctrico bajo",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Si el alternador no carga, el carro se apagará cuando se agote la batería. No te alejes de casa o taller.",
            causas = listOf("Batería débil", "Alternador que no carga", "Bornes flojos o sulfatados", "Correa de accesorios floja o rota"),
            pasos = listOf(
                Paso("Con el motor apagado mide la batería con un multímetro: debe dar 12.4 a 12.8 V. Menos de 12 V: cárgala o cámbiala.", "Multímetro", 1),
                Paso("Con el motor encendido debe dar 13.8 a 14.7 V (lo ves también en En vivo). Si no pasa de 13 V, el alternador no carga.", "Multímetro o esta app", 1),
                Paso("Limpia y aprieta los bornes de la batería (agua con bicarbonato y cepillo).", "Llave de 10 mm, cepillo", 1),
                Paso("Revisa la correa de accesorios: sin grietas y bien tensa.", "Linterna", 1),
                Paso("Si el alternador no carga, hay que repararlo o cambiarlo.", "Taller", 3)
            )
        ),
        Falla(
            codigo = "P0563",
            titulo = "Voltaje del sistema eléctrico alto",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Evita manejar mucho: el voltaje alto puede dañar la batería y la electrónica.",
            causas = listOf("Regulador del alternador dañado", "Batería con conexiones malas", "Problema en la computadora (raro)"),
            pasos = listOf(
                Paso("En En vivo revisa el voltaje con el motor encendido: si pasa de 15 V, el regulador del alternador falla.", "Esta app", 1),
                Paso("Revisa que los bornes estén firmes.", "Llave de 10 mm", 1),
                Paso("Lleva el alternador a revisar o cámbialo.", "Taller", 3)
            )
        ),

        Falla(
            codigo = "P0401",
            titulo = "Flujo insuficiente en el sistema EGR",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, puedes manejar. Puede notarse ralentí inestable o golpeteo ligero al acelerar.",
            causas = listOf("Válvula EGR tapada por carbón", "Conductos del EGR obstruidos", "Válvula EGR defectuosa"),
            pasos = listOf(
                Paso("Desmonta la válvula EGR y revisa si está llena de carbón. Límpiala con limpiador de carburador o de EGR.", "Llaves, limpiador de EGR, empaque nuevo", 2),
                Paso("Limpia los conductos de admisión y escape de la EGR con un destornillador o cepillo.", "Cepillo, limpiador", 2),
                Paso("Si la válvula no se mueve o no cierra, cámbiala.", "Llaves", 2)
            )
        ),
        Falla(
            codigo = "P0402",
            titulo = "Flujo excesivo en el sistema EGR",
            gravedad = Gravedad.BAJA,
            puedeManejar = "Sí, pero puede tener ralentí inestable o apagarse.",
            causas = listOf("Válvula EGR pegada abierta", "Carbón en el asiento de la válvula"),
            pasos = listOf(
                Paso("Desmonta la EGR y limpia el asiento; si queda pegada abierta, cámbiala.", "Llaves, limpiador de EGR, empaque nuevo", 2),
                Paso("Revisa mangueras de vacío del actuador de la EGR.", "Linterna", 1)
            )
        ),

        Falla(
            codigo = "P0011",
            titulo = "Sincronización del árbol de levas adelantada (banco 1)",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Con cuidado. Si hay ruido de cadena, no sigas manejando.",
            causas = listOf("Nivel o calidad de aceite incorrecto", "Solenoide de la válvula VVT sucio o dañado", "Cadena de tiempo estirada"),
            pasos = sincroPasos()
        ),
        Falla(
            codigo = "P0014",
            titulo = "Sincronización del árbol de levas adelantada (banco 1, escape)",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Con cuidado. Si hay ruido de cadena, no sigas manejando.",
            causas = listOf("Nivel o calidad de aceite incorrecto", "Solenoide VVT sucio o dañado", "Cadena de tiempo estirada"),
            pasos = sincroPasos()
        ),
        Falla(
            codigo = "P0016",
            titulo = "Sincronización entre el cigüeñal y el árbol de levas",
            gravedad = Gravedad.ALTA,
            puedeManejar = "Evita manejar: si la cadena o la correa de tiempo salta, el motor puede dañarse seriamente.",
            causas = listOf("Cadena o correa de tiempo estirada o saltada", "Sensor del cigüeñal o de levas", "Solenoide VVT"),
            pasos = sincroPasos()
        ),

        Falla(
            codigo = "P0700",
            titulo = "Falla en el sistema de control de la transmisión",
            gravedad = Gravedad.MEDIA,
            puedeManejar = "Puedes llegar al taller si la caja cambia bien. Si patina o golpea fuerte, no sigas manejando.",
            causas = listOf("La computadora de la transmisión guardó un código propio (P07xx)", "Nivel o estado del aceite de transmisión", "Solenoides o sensores de la caja"),
            pasos = listOf(
                Paso("Este código solo avisa que la caja tiene una falla. Hace falta leer los códigos P07xx de la transmisión: busca otros códigos en esta lista.", "Esta app", 1),
                Paso("Revisa el nivel y el color del aceite de transmisión (rojo claro es normal; marrón oscuro y olor a quemado no).", "Varilla / según el manual", 2),
                Paso("Si el aceite está quemado o la caja patina, lleva el carro a un taller de transmisiones.", "Taller", 3)
            )
        )
    )

    // ------------------------------------------------------------------
    // Pasos reutilizables
    // ------------------------------------------------------------------

    private fun evapPasos(): List<Paso> = listOf(
        Paso("Aprieta la tapa de gasolina hasta oír 3 clics. Revisa que el sello de goma no esté roto o reseco; una tapa nueva cuesta poco.", "", 1),
        Paso("Borra el código y maneja unos días: el sistema EVAP solo se vuelve a probar en ciertas condiciones, no es inmediato.", "Esta app", 1),
        Paso("Si regresa, revisa las mangueras cerca del tanque y del filtro de carbón (canister) buscando grietas.", "Linterna", 2),
        Paso("Revisa la válvula de purga: con el motor encendido debe hacer clic. Si está pegada, cámbiala.", "Llaves", 2),
        Paso("Si no encuentras la fuga, un taller puede hacer una prueba con humo.", "Taller", 3)
    )

    private fun mafPasos(): List<Paso> = listOf(
        Paso("Revisa el filtro de aire y que el tubo de admisión esté bien apretado y sin roturas.", "Destornillador", 1),
        Paso("Limpia el sensor MAF con limpiador de MAF y déjalo secar. No lo toques con los dedos.", "Limpiador de MAF", 1),
        Paso("Revisa el conector del MAF: pines limpios y bien insertado.", "Limpiador de contactos", 1),
        Paso("En En vivo mira el flujo de aire en ralentí: debe estar entre 2 y 6 g/s en motores pequeños. Si es 0 o muy alto, el sensor falla.", "Esta app", 1),
        Paso("Si sigue igual, cambia el sensor MAF.", "Destornillador", 2)
    )

    private fun tempRefrigPasos(): List<Paso> = listOf(
        Paso("Con el motor frío, revisa el nivel de refrigerante.", "", 1),
        Paso("Revisa el conector del sensor de temperatura: limpio, firme y sin humedad.", "Limpiador de contactos", 2),
        Paso("En En vivo compara la temperatura del refrigerante con el ambiente con el motor frío: deben ser parecidas. Si marca -40 o 215 °C, el sensor o el cable están dañados.", "Esta app", 1),
        Paso("Cambia el sensor (con el motor frío) y rellena el refrigerante que se pierda.", "Llave de dado, refrigerante", 2)
    )

    private fun ralentiPasos(): List<Paso> = listOf(
        Paso("Limpia el cuerpo de aceleración con limpiador especial, con cuidado de no forzar la mariposa en motores electrónicos.", "Limpiador de cuerpo de aceleración, trapo", 2),
        Paso("Busca fugas de vacío (mangueras sueltas, empaque de admisión).", "Linterna", 1),
        Paso("Revisa el filtro de aire.", "Destornillador", 1),
        Paso("Tras limpiar, algunos carros necesitan reaprender el ralentí: déjalo encendido 10 minutos sin tocar el acelerador.", "", 1),
        Paso("Si sigue, la válvula IAC o el motor del acelerador necesitan cambio.", "Taller", 3)
    )

    private fun sincroPasos(): List<Paso> = listOf(
        Paso("Revisa el nivel de aceite con el motor frío y apagado: debe estar entre las marcas de la varilla. Si está bajo, rellénalo con el aceite que pide tu manual.", "Varilla", 1),
        Paso("Si el aceite está sucio o viejo, cámbialo y el filtro. El sistema VVT es muy sensible al aceite.", "Aceite, filtro, llave de filtro", 2),
        Paso("Borra el código y comprueba si regresa. Si es solo aceite, desaparece.", "Esta app", 1),
        Paso("Si hay ruido de cadena o regresa el código, hay que revisar el solenoide VVT y la cadena o correa de tiempo en el taller.", "Taller", 3)
    )

    // ------------------------------------------------------------------
    // Fichas generadas
    // ------------------------------------------------------------------

    private fun cilindro(n: Int): Falla {
        val codigo = "P03" + (if (n < 10) "0$n" else if (n == 10) "10" else if (n == 11) "11" else "12")
        return Falla(
            codigo = codigo,
            titulo = "Falla de encendido en el cilindro $n",
            gravedad = Gravedad.ALTA,
            puedeManejar = "Si la luz Check Engine PARPADEA, detente: seguir manejando puede destruir el catalizador. Si está fija y el carro anda aceptable, puedes ir al taller manejando suave.",
            causas = listOf(
                "Bujía del cilindro $n gastada o sucia",
                "Bobina de encendido del cilindro $n defectuosa",
                "Inyector del cilindro $n tapado o con falla",
                "Fuga de vacío cerca de ese cilindro",
                "Baja compresión (válvula, anillos o empaque de culata)"
            ),
            pasos = listOf(
                Paso("Cambia de lugar la bobina del cilindro $n con la de otro cilindro. Borra el código, maneja y vuelve a leer: si el código cambia al otro cilindro, la bobina está mala.", "Dado o destornillador", 2),
                Paso("Saca la bujía del cilindro $n y compárala con las otras. Electrodo gastado, aceite o depósitos negros o blancos significan que hay que cambiarlas (cámbialas todas juntas).", "Llave de bujías, extensión, torquímetro", 2),
                Paso("Si con bobina y bujía buenas sigue igual, escucha el inyector con un destornillador largo apoyado en él: debe hacer 'tic-tic' constante. Si no suena, revisa conector y fusible, o limpia o cambia el inyector.", "Destornillador largo", 3),
                Paso("Pide una prueba de compresión del cilindro $n. Si es muy distinta a los demás, es un problema mecánico y hay que llevarlo al taller.", "Compresómetro", 3),
                Paso("Después de reparar: borra el código y verifica manejando 20 a 30 minutos.", "Esta app", 1)
            )
        )
    }

    private fun sensorO2(codigo: String, titulo: String): Falla = Falla(
        codigo = codigo,
        titulo = titulo,
        gravedad = Gravedad.BAJA,
        puedeManejar = "Sí, puedes manejar. A la larga gastarás más gasolina y puedes dañar el catalizador, así que no lo dejes mucho tiempo.",
        causas = listOf(
            "Sensor de oxígeno desgastado (muy común después de 100 000 km)",
            "Calentador interno del sensor quemado",
            "Fusible del calentador",
            "Cable o conector quemado, roto o con aceite",
            "Fuga de escape cerca del sensor"
        ),
        pasos = listOf(
            Paso("Identifica cuál sensor es: el banco 1 es el lado del cilindro 1; sensor 1 está antes del catalizador y sensor 2 está después.", "", 1),
            Paso("Revisa el cable y el conector del sensor: busca cables fundidos por el escape o aceite en el conector.", "Linterna", 1),
            Paso("Si el código es de calentador, revisa el fusible del calentador del sensor O2 en la caja de fusibles.", "Pinzas de fusible", 1),
            Paso("Busca fugas en el escape cerca del sensor (sonido de soplido al acelerar).", "Linterna", 1),
            Paso("Cambia el sensor con una llave especial para sensores de oxígeno. Usa uno del mismo tipo para tu carro.", "Llave para sensor O2", 2),
            Paso("Borra el código y verifica después de manejar.", "Esta app", 1)
        )
    )

    /** Guía general para códigos que no están en la base, según la familia del código. */
    private fun generica(codigo: String): Falla {
        val tipo = if (codigo.length >= 5) codigo[0] else 'P'
        val especial = codigo.length >= 5 && (codigo[1] == '1' || codigo[1] == '3')
        val sub = if (codigo.length >= 5) codigo[2] else '0'

        val sistema = when (tipo) {
            'P' -> when (sub) {
                '0' -> "Control de combustible, aire y emisiones auxiliares"
                '1', '2' -> "Medición de combustible y aire / inyectores"
                '3' -> "Sistema de encendido o fallas de encendido"
                '4' -> "Control de emisiones (EGR, catalizador, EVAP)"
                '5' -> "Velocidad, ralentí y entradas auxiliares"
                '6' -> "Computadora y circuitos de salida"
                '7', '8', '9' -> "Transmisión"
                else -> "Motor o transmisión"
            }
            'C' -> "Chasis: frenos ABS, tracción, suspensión o dirección"
            'B' -> "Carrocería: airbags, aire acondicionado, asientos, luces o cierre"
            'U' -> "Comunicación entre las computadoras del carro (red CAN)"
            else -> "Sistema del vehículo"
        }

        val tipoCodigo = if (especial) {
            "Código propio del fabricante: el significado exacto depende de la marca y el modelo."
        } else {
            "Código genérico estándar, igual en todas las marcas."
        }

        val gravedad = when (tipo) {
            'C' -> Gravedad.MEDIA
            'B' -> Gravedad.MEDIA
            'U' -> Gravedad.MEDIA
            else -> Gravedad.MEDIA
        }

        val manejar = when (tipo) {
            'C' -> "Si el código es de frenos o dirección, ten mucho cuidado: el ABS o el control de tracción pueden no funcionar. Maneja despacio y deja más distancia."
            'B' -> "Si es de airbags, el sistema de seguridad puede no activarse en un choque. Hazlo revisar pronto. No manipules conectores de airbags tú mismo."
            'U' -> "Puede que varias luces del tablero estén encendidas y algunos módulos no respondan. Revisa que el carro maneje normal y ve al taller."
            else -> "Si el carro anda normal puedes seguir manejando, pero hazlo revisar pronto. Si hay jaloneos, humo, recalentamiento o la luz parpadea, detente."
        }

        val causas = when (tipo) {
            'U' -> listOf("Batería con voltaje bajo", "Conector o cable de comunicación dañado", "Módulo defectuoso", "Fusible quemado")
            'B' -> listOf("Conector flojo o sulfatado", "Sensor o módulo defectuoso", "Cableado dañado")
            'C' -> listOf("Sensor de rueda sucio o dañado", "Cableado dañado", "Falla del módulo ABS", "Nivel bajo de líquido de frenos")
            else -> listOf("Sensor o componente indicado por el código", "Cableado o conector dañado", "Fuga de vacío o de aire", "Falla de la computadora (menos común)")
        }

        val pasos = mutableListOf<Paso>()
        pasos.add(Paso("Busca el código junto con la marca, modelo y año (ejemplo: \"$codigo Kia Rio 2017\"). Muchas veces hay una causa conocida y una solución.", "", 1))
        if (tipo == 'U') {
            pasos.add(Paso("Mide la batería: debe dar al menos 12.4 V con el motor apagado. Un voltaje bajo causa muchos códigos U.", "Multímetro", 1))
        }
        pasos.add(Paso("Revisa visualmente el componente y su conector: cables rotos, conectores flojos, humedad o sulfato.", "Linterna, limpiador de contactos", 1))
        pasos.add(Paso("Revisa los fusibles relacionados en la caja de fusibles.", "Pinzas de fusible", 1))
        pasos.add(Paso("Borra el código y maneja unos 20 a 30 minutos. Si no regresa, fue algo pasajero.", "Esta app", 1))
        pasos.add(Paso("Si regresa y no encuentras la causa, lleva el carro al taller diciendo el código exacto. Así ahorras tiempo de diagnóstico.", "Taller", 3))

        return Falla(
            codigo = codigo,
            titulo = "$sistema",
            gravedad = gravedad,
            puedeManejar = manejar,
            causas = listOf(tipoCodigo) + causas,
            pasos = pasos,
            generico = true
        )
    }
}
