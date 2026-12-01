package com.mecanico.obd.data

data class Causa(
    val nombre: String,
    val frecuencia: String,
    val revisar: String,
    val dificultad: Int
)

data class Sintoma(
    val id: String,
    val titulo: String,
    val detalle: String,
    val seguridad: String?,
    val causas: List<Causa>
)

/** Para daños que no generan código en la computadora: ruidos, vibraciones, humo, olores... */
object Sintomas {
    val lista: List<Sintoma> = listOf(

        Sintoma(
            id = "no_arranca_clic",
            titulo = "No arranca: solo hace clic o no hace nada",
            detalle = "Pones la llave o presionas el botón y el motor no gira. Puede hacer un clic seco o no hacer ningún ruido.",
            seguridad = null,
            causas = listOf(
                Causa("Batería descargada", "Muy común",
                    "Mide con multímetro: 12.4 a 12.8 V es buena; menos de 12 V no tiene fuerza para arrancar. Si las luces del tablero casi no prenden o se apagan al girar la llave, es la batería. Prueba con cargador o pasando corriente con cables.", 1),
                Causa("Bornes de batería flojos o sulfatados", "Muy común",
                    "Mira si hay polvo blanco o verde en los bornes. Límpialos con agua y bicarbonato, aprieta bien y vuelve a probar.", 1),
                Causa("Motor de arranque o solenoide", "Común",
                    "Si las luces prenden fuertes pero solo oyes un clic al arrancar, es el arranque. Un golpecito al motor de arranque a veces lo hace girar una vez (solo para llegar al taller).", 3),
                Causa("Fusible o relé de arranque", "Menos común",
                    "Revisa en la caja de fusibles el fusible y relé de arranque. Cambia el relé por uno igual para probar.", 1),
                Causa("Caja automática no está en P o N", "Menos común",
                    "Prueba mover la palanca a N y arrancar. Si arranca en N, el interruptor de neutral está desajustado.", 2)
            )
        ),

        Sintoma(
            id = "no_arranca_gira",
            titulo = "No arranca: el motor gira pero no enciende",
            detalle = "El motor da vueltas con normalidad pero no prende, o prende y se apaga enseguida.",
            seguridad = null,
            causas = listOf(
                Causa("Sin gasolina o bomba de combustible", "Muy común",
                    "Revisa el nivel de combustible. Pon el contacto (sin arrancar): debes oír un zumbido corto en el tanque de unos 2 segundos. Si no se oye, revisa fusible y relé de la bomba.", 1),
                Causa("Filtro de combustible tapado", "Común",
                    "Si el carro se ahogaba o perdía fuerza antes de dejar de arrancar, puede ser el filtro o la bomba débil.", 3),
                Causa("Sensor del cigüeñal", "Común",
                    "Si al arrancar el tacómetro no se mueve nada, suele ser este sensor. Lee los códigos con esta app (P0335).", 2),
                Causa("Bujías o bobinas mojadas", "Menos común",
                    "Si huele a gasolina y arrancaste muchas veces, pisa el acelerador a fondo mientras arrancas unos segundos para desahogarlo.", 2),
                Causa("Sistema antirrobo/inmovilizador", "Menos común",
                    "Mira si hay una luz de llave o candado parpadeando en el tablero. Prueba con la otra llave.", 1)
            )
        ),

        Sintoma(
            id = "se_apaga_jalonea",
            titulo = "Se apaga solo, jalonea o el ralentí está inestable",
            detalle = "El motor tiembla en ralentí, se apaga al detenerte, jalonea al acelerar o pierde fuerza.",
            seguridad = "Si el carro se apaga en marcha, pierdes asistencia del freno y de la dirección. Sepárate del tráfico con calma y detente.",
            causas = listOf(
                Causa("Bujías o bobinas gastadas", "Muy común",
                    "Revisa cuántos kilómetros tienen las bujías y cambia si pasan de lo que dice el manual. Lee los códigos (P030x) con esta app.", 2),
                Causa("Cuerpo de aceleración o sensor MAF sucio", "Muy común",
                    "Limpia el cuerpo de aceleración y el MAF con sus limpiadores específicos.", 1),
                Causa("Fuga de vacío", "Común",
                    "Busca mangueras sueltas o agrietadas y silbidos con el motor encendido. En En vivo mira si el ajuste de combustible largo está por encima de +10 %.", 1),
                Causa("Filtro de combustible o bomba", "Común",
                    "Si falla más al subir cuestas o acelerar fuerte, sospecha de combustible.", 3),
                Causa("Alternador o batería", "Menos común",
                    "Mira el voltaje en En vivo: con el motor encendido debe estar entre 13.8 y 14.7 V.", 1)
            )
        ),

        Sintoma(
            id = "ruido_frenar",
            titulo = "Ruido al frenar (chillido, raspado)",
            detalle = "Chirrido agudo, raspado metálico o rechinido al pisar el freno.",
            seguridad = "Un raspado metálico fuerte significa que las pastillas se acabaron y está dañando los discos. Frena con cuidado y repáralo cuanto antes. Si el pedal baja de más, se siente esponjoso o el carro jala al frenar, no manejes.",
            causas = listOf(
                Causa("Pastillas de freno gastadas", "Muy común",
                    "Mira el grosor de la pastilla por la rueda: menos de 3 mm es cambio. Un chillido agudo constante suele ser el indicador de desgaste.", 2),
                Causa("Discos rayados o con borde", "Común",
                    "Pasa el dedo por el disco: si hay un escalón o rayas profundas hay que rectificar o cambiar.", 3),
                Causa("Pastillas nuevas o de mala calidad", "Común",
                    "Chillido leve en pastillas nuevas puede quitarse después de unos días de uso.", 1),
                Causa("Pasadores o mordaza sin lubricar", "Menos común",
                    "Limpia y engrasa los pasadores con grasa para frenos.", 2),
                Causa("Piedrita entre el disco y el protector", "Menos común",
                    "Un ruido metálico leve que cambia con la velocidad puede ser una piedrita atrapada.", 1)
            )
        ),

        Sintoma(
            id = "ruido_huecos",
            titulo = "Golpeteo o ruido al pasar huecos y topes",
            detalle = "Se oye un golpe, traqueteo o crujido de la suspensión al pasar huecos, topes o curvas.",
            seguridad = "Si además hay vibración fuerte o el carro jala, no manejes a velocidad alta hasta revisarlo.",
            causas = listOf(
                Causa("Amortiguadores gastados o sus soportes", "Muy común",
                    "Empuja una esquina del carro hacia abajo: si rebota más de 1 vez y media, el amortiguador está vencido. Mira si hay aceite escurriendo.", 3),
                Causa("Bujes o gomas de la barra estabilizadora", "Muy común",
                    "Un ruido seco al pasar topes despacio suele ser el terminal de la barra estabilizadora. Revisa si tiene juego.", 2),
                Causa("Rótulas o terminales de dirección", "Común",
                    "Con la rueda levantada, muévela de arriba a abajo y de lado a lado: si hay juego o golpeteo, hay que cambiarlas.", 3),
                Causa("Soportes de motor o caja", "Menos común",
                    "Si el golpe se siente al acelerar o frenar de golpe, revisa los soportes.", 3),
                Causa("Protector o escape suelto", "Menos común",
                    "Un ruido metálico de traqueteo puede ser un protector flojo o el escape rozando.", 1)
            )
        ),

        Sintoma(
            id = "ruido_girar",
            titulo = "Ruido al girar el volante",
            detalle = "Chillido, zumbido o clics al girar el volante, parado o en movimiento.",
            seguridad = null,
            causas = listOf(
                Causa("Líquido de dirección bajo (si tiene dirección hidráulica)", "Muy común",
                    "Revisa el nivel en el depósito. Un quejido al girar a tope suele ser falta de líquido o correa floja.", 1),
                Causa("Junta homocinética desgastada", "Común",
                    "Un 'clic-clic-clic' al girar con el volante lleno y acelerando es típico de la junta homocinética (guardapolvo roto y grasa afuera).", 3),
                Causa("Soporte del amortiguador delantero", "Común",
                    "Un crujido al girar parado suele venir del soporte superior.", 3),
                Causa("Rodamiento de rueda", "Menos común",
                    "Zumbido que cambia al girar a un lado u otro y aumenta con la velocidad.", 3)
            )
        ),

        Sintoma(
            id = "chillido_correa",
            titulo = "Chillido en el motor (correa)",
            detalle = "Un chillido agudo al arrancar, al encender el aire acondicionado o al girar el volante a tope.",
            seguridad = null,
            causas = listOf(
                Causa("Correa de accesorios gastada o floja", "Muy común",
                    "Revisa si tiene grietas, partes lisas o desgaste. Debe poder girarse solo ~90° entre dos poleas.", 2),
                Causa("Tensor o polea con rodamiento dañado", "Común",
                    "Con el motor apagado, gira las poleas con la mano: si hacen ruido o tienen juego, están malas.", 3),
                Causa("Correa mojada o contaminada", "Menos común",
                    "Un chillido solo al arrancar en días húmedos puede ser normal; si hay aceite o refrigerante en la correa, repara la fuga.", 1)
            )
        ),

        Sintoma(
            id = "vibracion",
            titulo = "Vibración",
            detalle = "El volante, el asiento o todo el carro vibra. Fíjate cuándo ocurre.",
            seguridad = "Si la vibración es fuerte de repente, detente y revisa las llantas: una llanta con bulto o una tuerca floja puede ser peligrosa.",
            causas = listOf(
                Causa("Al frenar: discos deformados", "Muy común",
                    "Si el volante o el pedal vibran solo al frenar, los discos delanteros están deformados. Hay que rectificar o cambiar.", 3),
                Causa("A 80–110 km/h: llantas desbalanceadas", "Muy común",
                    "Balancea las llantas. Revisa si hay bultos o desgaste raro en el costado.", 1),
                Causa("Al acelerar: junta homocinética o eje", "Común",
                    "Una vibración que aparece al acelerar y baja al soltar suele venir de una junta.", 3),
                Causa("En ralentí: soportes de motor o falla de encendido", "Común",
                    "Si tiembla parado, lee códigos de fallas de encendido. Si no hay, revisa los soportes del motor.", 2),
                Causa("Todo el tiempo: llanta con bulto o rueda doblada", "Menos común",
                    "Revisa los costados de las llantas y los rines por golpes.", 1)
            )
        ),

        Sintoma(
            id = "jala_lado",
            titulo = "El carro jala hacia un lado o el volante está torcido",
            detalle = "Sueltas el volante en una vía plana y el carro se va hacia un lado, o el volante no queda derecho.",
            seguridad = null,
            causas = listOf(
                Causa("Presión de llantas desigual", "Muy común",
                    "Revisa la presión en frío de las cuatro llantas con la cifra del manual o la etiqueta de la puerta.", 1),
                Causa("Alineación", "Muy común",
                    "Si las presiones están bien, haz alinear y balancear.", 2),
                Causa("Freno pegado", "Común",
                    "Después de manejar, toca con cuidado el centro de cada rueda: si una está mucho más caliente, el freno está pegado.", 3),
                Causa("Desgaste de suspensión", "Menos común",
                    "Rótulas, terminales o bujes con juego.", 3)
            )
        ),

        Sintoma(
            id = "humo",
            titulo = "Humo por el escape",
            detalle = "Sale humo del escape. El color indica la causa.",
            seguridad = "Humo blanco espeso y dulce junto con subida de temperatura: detén el motor, puede haber empaque de culata dañado.",
            causas = listOf(
                Causa("Humo blanco fino al arrancar en frío", "Muy común (normal)",
                    "Es vapor de agua. Si desaparece cuando el motor calienta, es normal.", 1),
                Causa("Humo blanco espeso y dulce que no se va", "Menos común (grave)",
                    "Pérdida de refrigerante sin fuga visible, humo blanco constante y recalentamiento: empaque de culata. Detén el uso y ve al taller.", 3),
                Causa("Humo azul: quema aceite", "Común",
                    "Revisa el nivel de aceite con frecuencia. Puede ser válvula PCV tapada, sellos de válvulas o anillos.", 3),
                Causa("Humo negro: mezcla rica", "Común",
                    "Filtro de aire sucio, sensor MAF o inyectores. Revisa códigos P0172 con esta app.", 1)
            )
        ),

        Sintoma(
            id = "recalienta",
            titulo = "Se recalienta (la aguja sube)",
            detalle = "El indicador de temperatura sube a la zona roja o se enciende la luz de temperatura.",
            seguridad = "Detén el motor lo antes posible en un lugar seguro. NO abras la tapa del radiador ni del depósito con el motor caliente: puede salir refrigerante hirviendo. Espera al menos 30 minutos.",
            causas = listOf(
                Causa("Poco refrigerante por fuga", "Muy común",
                    "Con el motor frío, revisa el nivel del depósito. Busca charcos de color verde, rosado o naranja bajo el carro, mangueras húmedas o el radiador mojado.", 1),
                Causa("El ventilador no enciende", "Muy común",
                    "Con el aire acondicionado prendido o con el motor caliente, el ventilador del radiador debe girar. Si no, revisa fusible y relé.", 2),
                Causa("Termostato pegado cerrado", "Común",
                    "La manguera superior del radiador está caliente pero la inferior sigue fría.", 2),
                Causa("Radiador sucio o tapado", "Común",
                    "Revisa si el panal está lleno de basura por fuera, o lleno de sarro por dentro.", 3),
                Causa("Bomba de agua", "Menos común",
                    "Fuga por el agujero de la bomba o ruido de rodamiento. Hay que cambiarla.", 3)
            )
        ),

        Sintoma(
            id = "luces_tablero",
            titulo = "Luces encendidas en el tablero",
            detalle = "Se enciende una luz roja o amarilla en el tablero.",
            seguridad = "Luz roja de ACEITE: apaga el motor de inmediato, sin presión de aceite el motor se destruye en minutos. Luz roja de FRENOS: revisa freno de mano y nivel de líquido; si sigue, no manejes.",
            causas = listOf(
                Causa("Check Engine (motor amarillo)", "Muy común",
                    "Lee los códigos con la pestaña Códigos de esta app y sigue la guía. Si PARPADEA, detente.", 1),
                Causa("Luz de batería (roja)", "Común",
                    "El alternador no carga. Apaga todo lo eléctrico y ve a un taller. Revisa también la correa.", 2),
                Causa("Luz de aceite (roja)", "Común",
                    "Apaga el motor y espera unos minutos para medir el nivel. Si el nivel es bueno, puede ser el sensor o la bomba: no manejes.", 1),
                Causa("Luz de ABS o de tracción", "Común",
                    "Suele ser un sensor de rueda sucio o dañado. Los frenos normales siguen funcionando pero sin ABS.", 3),
                Causa("Presión de llantas (TPMS)", "Muy común",
                    "Revisa la presión de las cuatro llantas.", 1)
            )
        ),

        Sintoma(
            id = "gasto",
            titulo = "Gasta mucha gasolina",
            detalle = "El carro gasta más gasolina que antes.",
            seguridad = null,
            causas = listOf(
                Causa("Llantas con poca presión", "Muy común",
                    "Revisa la presión en frío. Cada 5 psi de menos aumenta el consumo.", 1),
                Causa("Filtro de aire sucio", "Muy común",
                    "Cámbialo si está negro o tapado.", 1),
                Causa("Bujías gastadas", "Común",
                    "Cámbialas según los kilómetros del manual.", 2),
                Causa("Sensor de oxígeno o MAF", "Común",
                    "Lee códigos con esta app. En En vivo mira que los ajustes de combustible estén cerca de 0 %.", 1),
                Causa("Termostato pegado abierto", "Común",
                    "Si el motor tarda mucho en calentar o nunca llega a 85–95 °C, la mezcla se queda rica.", 2),
                Causa("Frenos pegados o alineación", "Menos común",
                    "Un freno pegado hace que el carro cueste mover y gaste más.", 3)
            )
        ),

        Sintoma(
            id = "olores",
            titulo = "Olores raros",
            detalle = "Notas un olor distinto dentro o fuera del carro.",
            seguridad = "Olor a gasolina fuerte: apaga el motor, no fumes ni uses fuego y revisa el carro. Puede haber una fuga de combustible peligrosa.",
            causas = listOf(
                Causa("Olor a gasolina", "Común",
                    "Revisa la tapa del tanque, las mangueras de combustible y los inyectores por fugas.", 2),
                Causa("Olor a quemado (plástico o goma)", "Común",
                    "Puede ser algo plástico rozando el escape, una correa patinando o frenos recalentados.", 2),
                Causa("Olor a aceite quemado", "Común",
                    "Una fuga de aceite cae sobre el múltiple de escape. Revisa los empaques de tapa de válvulas.", 2),
                Causa("Olor dulce (como jarabe)", "Común",
                    "Fuga de refrigerante: revisa mangueras, radiador y la calefacción.", 2),
                Causa("Olor a huevo podrido", "Menos común",
                    "Mezcla rica y catalizador sobrecargado. Lee los códigos del motor.", 3)
            )
        ),

        Sintoma(
            id = "fugas",
            titulo = "Fuga de líquido debajo del carro",
            detalle = "Encuentras un charco o manchas bajo el carro. El color ayuda a saber qué es.",
            seguridad = "Una fuga de líquido de frenos (casi transparente, amarillento y resbaloso) es peligrosa: no manejes.",
            causas = listOf(
                Causa("Verde, rosado o naranja: refrigerante", "Muy común",
                    "Fuga en una manguera, el radiador o la bomba de agua. Revisa el nivel y no manejes si se recalienta.", 2),
                Causa("Marrón o negro: aceite de motor", "Muy común",
                    "Fuga por el tapón del cárter, el filtro o los empaques. Revisa el nivel de aceite.", 2),
                Causa("Rojo o rosado aceitoso: transmisión o dirección", "Común",
                    "Revisa el nivel de líquido de la transmisión o la dirección.", 3),
                Causa("Claro y aceitoso: líquido de frenos", "Menos común (peligroso)",
                    "Revisa el nivel en el depósito del freno. No manejes.", 3),
                Causa("Agua clara sin olor: normal", "Muy común (normal)",
                    "Si es agua y el aire acondicionado estaba encendido, es condensación normal.", 1)
            )
        ),

        Sintoma(
            id = "aire",
            titulo = "El aire acondicionado no enfría",
            detalle = "El A/C sopla pero no sale frío, o enfría poco.",
            seguridad = null,
            causas = listOf(
                Causa("Poco gas refrigerante por fuga", "Muy común",
                    "Si el compresor se prende y se apaga muy seguido, falta gas. Hay que buscar la fuga y recargar en un taller.", 3),
                Causa("Filtro de cabina sucio", "Muy común",
                    "Si sale poco aire aunque esté al máximo, cambia el filtro de polen (casi siempre detrás de la guantera).", 1),
                Causa("El compresor no engancha", "Común",
                    "Oye si hace clic al prender el A/C. Revisa fusible y relé del compresor.", 2),
                Causa("Ventilador del condensador no gira", "Común",
                    "Con el A/C prendido, el ventilador frente al radiador debe girar.", 2),
                Causa("Condensador sucio", "Común",
                    "Limpia con agua suave y cepillo, de adentro hacia afuera.", 1)
            )
        ),

        Sintoma(
            id = "transmision",
            titulo = "La caja automática patina, golpea o tarda en engranar",
            detalle = "Al cambiar sientes un golpe, las revoluciones suben sin avanzar o tarda en entrar la marcha.",
            seguridad = "Si patina mucho o no avanza, no sigas manejando: puedes dañar la caja.",
            causas = listOf(
                Causa("Aceite de transmisión bajo o quemado", "Muy común",
                    "Revisa nivel y color. Debe ser rojo claro; marrón oscuro y olor a quemado indican desgaste.", 2),
                Causa("Aceite que lleva mucho sin cambiarse", "Muy común",
                    "Revisa el manual: normalmente cada 60 000 a 80 000 km.", 2),
                Causa("Solenoides o sensores", "Común",
                    "Lee los códigos P07xx con esta app.", 3),
                Causa("Desgaste interno", "Menos común",
                    "Si el aceite ya se cambió y sigue igual, requiere taller especializado.", 3)
            )
        )
    )
}
