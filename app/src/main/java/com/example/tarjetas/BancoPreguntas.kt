package com.example.tarjetas

/**
 * Una pregunta de las tarjetas. En [opciones] la respuesta correcta es la que indica [correcta].
 * En las tarjetas, la respuesta es la opción correcta; las de verdadero o falso tienen solo dos opciones.
 */
class Pregunta(
    val categoria: String,
    val texto: String,
    val opciones: List<String>,
    val correcta: Int,
    val dato: String
) {
    /** Identificador estable para recordar qué preguntas ya salieron. */
    val clave: String get() = texto.hashCode().toString()

    /** Devuelve la misma pregunta con las opciones en otro orden (el verdadero/falso no se mezcla). */
    fun mezclada(): Pregunta {
        if (opciones.size <= 2) return this
        val textoCorrecto = opciones[correcta]
        val nuevas = opciones.shuffled()
        return Pregunta(categoria, texto, nuevas, nuevas.indexOf(textoCorrecto), dato)
    }
}

object BancoPreguntas {

    /** La primera opción que se escribe es la correcta; se mezclan al armar la ronda. */
    private fun p(
        categoria: String, texto: String,
        correcta: String, b: String, c: String, d: String, dato: String
    ) = Pregunta(categoria, texto, listOf(correcta, b, c, d), 0, dato)

    private fun vf(categoria: String, afirmacion: String, esVerdad: Boolean, dato: String) =
        Pregunta(categoria, afirmacion, listOf("Verdadero", "Falso"), if (esVerdad) 0 else 1, dato)

    val todas: List<Pregunta> = listOf(
        // ---------- Ecuador ----------
        p("Ecuador", "¿Cuál es la capital de Ecuador?",
            "Quito", "Guayaquil", "Cuenca", "Ambato",
            "Quito está a unos 2.800 metros de altura, entre las capitales más altas del mundo."),
        p("Ecuador", "¿De dónde viene el nombre del país?",
            "De la línea ecuatorial", "De un río de la Amazonía", "De un volcán", "De un explorador español",
            "Ecuador significa justamente eso: el país está cruzado por la línea imaginaria de latitud 0°."),
        p("Ecuador", "¿Cuántas regiones naturales tiene Ecuador, contando Galápagos?",
            "Cuatro", "Tres", "Cinco", "Seis",
            "Son la Costa, la Sierra, la Amazonía y la región Insular."),
        p("Ecuador", "¿En qué año fue el Primer Grito de Independencia de Quito?",
            "1809", "1789", "1822", "1830",
            "Fue el 10 de agosto. La independencia definitiva llegó con la batalla de Pichincha, el 24 de mayo de 1822."),
        p("Ecuador", "¿Qué moneda usa Ecuador desde el año 2000?",
            "El dólar estadounidense", "El sucre", "El peso", "El euro",
            "Antes se usaba el sucre, que llevaba el nombre del mariscal Antonio José de Sucre."),
        p("Ecuador", "¿Cuál es el volcán más alto de Ecuador?",
            "Chimborazo", "Cotopaxi", "Tungurahua", "Cayambe",
            "Mide 6.263 metros y, por la forma de la Tierra, su cima es el punto más alejado del centro del planeta."),
        p("Ecuador", "¿Qué fruta es uno de los grandes productos de exportación de Ecuador?",
            "El banano", "La manzana", "La uva", "La cereza",
            "Ecuador es de los mayores exportadores de banano del mundo."),
        p("Ecuador", "¿Quién escribió la novela «Huasipungo»?",
            "Jorge Icaza", "Juan Montalvo", "Demetrio Aguilera Malta", "Jorge Carrera Andrade",
            "Se publicó en 1934 y es una de las obras más conocidas de la narrativa indigenista."),
        p("Ecuador", "¿Qué instrumento andino de viento, hecho de cañas, es típico de Ecuador?",
            "El rondador", "El sitar", "La gaita", "El banjo",
            "Es una flauta de pan con tubos de distinta longitud."),
        p("Ecuador", "Además del castellano, ¿qué idiomas son oficiales de relación intercultural según la Constitución?",
            "Kichwa y shuar", "Quechua y guaraní", "Inglés y francés", "Aymara y mapuche",
            "La Constitución de 2008 reconoce el castellano, el kichwa y el shuar como idiomas oficiales de relación intercultural."),
        p("Ecuador", "¿Qué río pasa junto a Guayaquil?",
            "El Guayas", "El Napo", "El Esmeraldas", "El Pastaza",
            "Se forma por la unión de los ríos Daule y Babahoyo."),
        p("Ecuador", "¿Qué ciudad ecuatoriana fue declarada en 1978 una de las primeras Patrimonio Cultural de la Humanidad?",
            "Quito", "Cuenca", "Guayaquil", "Loja",
            "Ese mismo año las islas Galápagos también entraron en la primera lista de la UNESCO."),
        p("Ecuador", "¿Qué ciclista ecuatoriano ganó el oro olímpico en la prueba de ruta de Tokio 2020?",
            "Richard Carapaz", "Jhonatan Narváez", "Jonathan Caicedo", "Alexander Cepeda",
            "La carrera se corrió en julio de 2021, porque los Juegos se aplazaron un año por la pandemia."),
        vf("Ecuador", "Los Andes recorren Ecuador de norte a sur.", true,
            "La cordillera forma el corredor andino, con la Sierra en medio de la Costa y la Amazonía."),

        // ---------- Geografía ----------
        p("Geografía", "¿Cuál es la capital de Australia?",
            "Canberra", "Sídney", "Melbourne", "Perth",
            "Se construyó como capital planificada para evitar la rivalidad entre Sídney y Melbourne."),
        p("Geografía", "¿Cuál es el océano más grande del planeta?",
            "El Pacífico", "El Atlántico", "El Índico", "El Ártico",
            "Cubre casi un tercio de la superficie de la Tierra."),
        p("Geografía", "¿Cuál es el país más extenso del mundo?",
            "Rusia", "Canadá", "China", "Estados Unidos",
            "Se extiende por once husos horarios."),
        p("Geografía", "¿Qué río atraviesa Egipto y fue clave para su civilización?",
            "El Nilo", "El Éufrates", "El Congo", "El Níger",
            "La mayor parte de la población egipcia vive junto al Nilo y su delta."),
        p("Geografía", "¿Cuál es la montaña más alta del mundo sobre el nivel del mar?",
            "El Everest", "El K2", "El Aconcagua", "El Kilimanjaro",
            "En 2020, China y Nepal acordaron una altura oficial de 8.848,86 metros."),
        p("Geografía", "¿Cuál es el desierto cálido más grande del mundo?",
            "El Sahara", "El Gobi", "El Atacama", "El Kalahari",
            "El Atacama, en Chile, es uno de los más áridos."),
        p("Geografía", "¿Cuál de estos países sudamericanos no tiene costa?",
            "Paraguay", "Perú", "Colombia", "Uruguay",
            "Bolivia es el otro país de Sudamérica sin salida al mar."),

        // ---------- Historia ----------
        p("Historia", "¿En qué año llegó Colón a América?",
            "1492", "1453", "1519", "1607",
            "Desembarcó el 12 de octubre en una isla de las Bahamas."),
        p("Historia", "¿Qué civilización levantó Machu Picchu?",
            "Los incas", "Los mayas", "Los aztecas", "Los muiscas",
            "Se cree que fue una residencia del emperador Pachacútec, a unos 2.400 metros de altura."),
        p("Historia", "¿En qué año terminó la Segunda Guerra Mundial?",
            "1945", "1939", "1948", "1918",
            "En Europa acabó en mayo y en el Pacífico, con la rendición de Japón, en septiembre."),
        p("Historia", "¿Cómo se llamó el país que Bolívar formó uniendo Venezuela, Colombia, Ecuador y Panamá?",
            "La Gran Colombia", "La Confederación Perú-Boliviana", "El Virreinato del Río de la Plata", "La República de Chile",
            "Se disolvió entre 1830 y 1831; en 1830 Ecuador se constituyó como república."),
        p("Historia", "¿En qué año comenzó la Revolución francesa?",
            "1789", "1776", "1804", "1815",
            "La toma de la Bastilla fue el 14 de julio de ese año."),
        p("Historia", "¿Qué muro cayó en 1989 y se volvió símbolo del fin de la Guerra Fría?",
            "El Muro de Berlín", "La Gran Muralla", "El Muro de Adriano", "La Línea Maginot",
            "Fue el 9 de noviembre; Alemania se reunificó en 1990."),
        p("Historia", "¿Qué civilización construyó ciudades como Tikal y Palenque?",
            "Los mayas", "Los olmecas", "Los toltecas", "Los zapotecas",
            "Tikal está en Guatemala y Palenque, en México."),

        // ---------- Ciencia ----------
        p("Ciencia", "¿Cuál es el planeta más grande del Sistema Solar?",
            "Júpiter", "Saturno", "Neptuno", "Urano",
            "Su Gran Mancha Roja es una tormenta que se observa desde hace siglos."),
        p("Ciencia", "¿Qué gas toman las plantas del aire para hacer la fotosíntesis?",
            "Dióxido de carbono", "Oxígeno", "Nitrógeno", "Hidrógeno",
            "Y liberan oxígeno como resultado del proceso."),
        p("Ciencia", "¿Cuántos huesos tiene el cuerpo de un adulto?",
            "206", "106", "306", "412",
            "Los bebés nacen con más, porque algunos se van fusionando con el crecimiento."),
        p("Ciencia", "¿Cuál es el órgano más grande del cuerpo humano?",
            "La piel", "El hígado", "El intestino delgado", "Los pulmones",
            "En un adulto cubre cerca de dos metros cuadrados."),
        p("Ciencia", "¿Por qué Marte se ve rojizo?",
            "Por el óxido de hierro de su suelo", "Por volcanes en erupción", "Porque está muy cerca del Sol", "Por una atmósfera de metano",
            "El polvo oxidado cubre buena parte de su superficie."),
        p("Ciencia", "¿Cuál es el animal terrestre más veloz?",
            "El guepardo", "El león", "El antílope", "El caballo",
            "Alcanza unos 100 km/h, pero solo en tramos cortos."),
        p("Ciencia", "¿Qué vitamina produce la piel con ayuda de la luz del sol?",
            "La vitamina D", "La vitamina C", "La vitamina A", "La vitamina B12",
            "Por eso se la conoce como la «vitamina del sol»."),
        p("Ciencia", "¿Qué metal es líquido a temperatura ambiente?",
            "El mercurio", "El plomo", "El aluminio", "El estaño",
            "Por ser tóxico, ya casi no se usa en los termómetros."),
        vf("Ciencia", "El Sol es una estrella.", true,
            "Es una estrella de tamaño mediano; hay muchas bastante más grandes."),
        vf("Ciencia", "Los murciélagos son ciegos.", false,
            "Ven bastante bien; además, muchos se orientan con ecolocación."),
        vf("Ciencia", "La Gran Muralla china se ve a simple vista desde la Luna.", false,
            "Los astronautas lo han desmentido: a esa distancia no se distingue."),
        vf("Ciencia", "Una persona usa solo el 10 % de su cerebro.", false,
            "Usamos todo el cerebro, aunque no todas las zonas a la vez."),
        vf("Ciencia", "El tomate es, botánicamente, una fruta.", true,
            "Se forma a partir de la flor y guarda las semillas."),

        // ---------- Tecnología ----------
        p("Tecnología", "¿Qué sensor del celular mide la aceleración, incluida la gravedad?",
            "El acelerómetro", "El giroscopio", "El barómetro", "El magnetómetro",
            "Por eso el teléfono sabe hacia dónde lo inclinas."),
        p("Tecnología", "¿Qué sensor suele apagar la pantalla cuando acercas el celular a la oreja?",
            "El de proximidad", "El de luz ambiental", "El de huellas", "El GPS",
            "Detecta si hay un objeto a pocos centímetros de la pantalla."),
        p("Tecnología", "¿Qué significan las siglas GPS?",
            "Sistema de Posicionamiento Global", "Sistema Gráfico de Pantalla", "Servicio General de Pagos", "Señal Global de Proximidad",
            "Funciona con una red de satélites que giran alrededor de la Tierra."),

        // ---------- Cultura ----------
        p("Cultura", "¿Quién pintó «La Gioconda», también llamada «Mona Lisa»?",
            "Leonardo da Vinci", "Miguel Ángel", "Rafael", "Botticelli",
            "Se exhibe en el Museo del Louvre, en París."),
        p("Cultura", "¿Quién escribió «Cien años de soledad»?",
            "Gabriel García Márquez", "Mario Vargas Llosa", "Julio Cortázar", "Pablo Neruda",
            "García Márquez recibió el Premio Nobel de Literatura en 1982."),
        p("Cultura", "¿Cuál es el idioma con más hablantes nativos del mundo?",
            "El chino mandarín", "El español", "El inglés", "El hindi",
            "El español ocupa el segundo lugar en hablantes nativos."),
        p("Cultura", "¿En qué año se publicó la primera parte de «Don Quijote de la Mancha»?",
            "1605", "1492", "1700", "1550",
            "La segunda parte salió diez años después, en 1615."),
        p("Cultura", "¿Qué fiesta andina se celebra alrededor del solsticio de junio?",
            "El Inti Raymi", "La Mama Negra", "El Carnaval de Barranquilla", "El Día de Muertos",
            "En Ecuador, las comunidades kichwa la celebran con música, danza y rituales."),

        // ---------- Sociedad ----------
        p("Sociedad", "¿A partir de qué edad se puede votar en Ecuador?",
            "A los 16 años", "A los 18 años", "A los 21 años", "A los 14 años",
            "Entre los 16 y los 17 años el voto es opcional; de los 18 a los 65, es obligatorio."),
        p("Sociedad", "¿Qué aprobó la ONU el 10 de diciembre de 1948?",
            "La Declaración Universal de los Derechos Humanos", "La Carta de las Naciones Unidas", "El Tratado de Versalles", "La Convención de Ginebra",
            "Por eso cada 10 de diciembre se celebra el Día de los Derechos Humanos."),
        p("Sociedad", "¿Qué mide la inflación?",
            "El aumento general de los precios", "La cantidad de empleos nuevos", "El valor del dólar frente al euro", "Lo que produce un país en un año",
            "Cuando sube, con el mismo dinero compras menos que antes."),
        p("Sociedad", "¿Qué significan las siglas PIB?",
            "Producto Interno Bruto", "Plan de Inversión Básica", "Precio Internacional del Barril", "Promedio de Ingresos Brutos",
            "Mide el valor de los bienes y servicios que produce un país en un periodo."),
        p("Sociedad", "¿Qué organismo agrupa a casi todos los países del mundo y tiene su sede principal en Nueva York?",
            "La ONU", "La OMS", "La UNESCO", "La OTAN",
            "Se fundó en 1945, al terminar la Segunda Guerra Mundial."),

        // ---------- Deportes ----------
        p("Deportes", "¿Qué selección ganó el Mundial de fútbol de 2022?",
            "Argentina", "Francia", "Croacia", "Brasil",
            "Se jugó en Catar y la final se definió por penales."),
        p("Deportes", "¿Cada cuántos años se celebran los Juegos Olímpicos de verano?",
            "Cada cuatro años", "Cada dos años", "Cada cinco años", "Cada seis años",
            "Los próximos serán en Los Ángeles, en 2028.")
    )

    /**
     * Arma una ronda con preguntas que el jugador aún no ha visto.
     * Si quedan menos de [cantidad] sin ver, reinicia el ciclo y devuelve true en el segundo valor.
     */
    fun armarRonda(vistas: Set<String>, cantidad: Int): Pair<List<Pregunta>, Boolean> {
        val nuevas = todas.filter { it.clave !in vistas }
        val reinicio = nuevas.size < cantidad
        val base = if (reinicio) todas else nuevas
        return base.shuffled().take(cantidad).map { it.mezclada() } to reinicio
    }
}
