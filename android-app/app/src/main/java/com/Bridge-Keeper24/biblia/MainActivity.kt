package com.Bridge-Keeper24.biblia

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Bridge-Keeper24.biblia.data.BibliaDatabase
import com.Bridge-Keeper24.biblia.data.Versiculo
import com.Bridge-Keeper24.biblia.data.Favorito
import com.Bridge-Keeper24.biblia.data.Bookmark
import com.Bridge-Keeper24.biblia.ui.theme.BibliaTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Mantener pantalla encendida
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        BibliaDatabase.initialize(this)
        
        setContent {
            // Estado para modo oscuro
            var isDarkTheme by remember { mutableStateOf(false) }
            
            BibliaTheme(darkTheme = isDarkTheme) {
                BibliaApp(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { isDarkTheme = !isDarkTheme }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibliaApp(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    // Estados principales
    var pantallaActual by remember { mutableStateOf("inicio") } // inicio, lectura, favoritos, bookmarks, busqueda
    var libroSeleccionado by remember { mutableStateOf(1) } // Génesis por defecto
    var capituloSeleccionado by remember { mutableStateOf(1) }
    var versiculos by remember { mutableStateOf<List<Versiculo>>(emptyList()) }
    var textoBusqueda by remember { mutableStateOf("") }
    var resultadosBusqueda by remember { mutableStateOf<List<Versiculo>>(emptyList()) }
    var favoritos by remember { mutableStateOf<List<Favorito>>(emptyList()) }
    var bookmarks by remember { mutableStateOf<List<Bookmark>>(emptyList()) }
    var tamanoLetra by remember { mutableStateOf(16f) }
    var versiculoDelDia by remember { mutableStateOf<Versiculo?>(null) }
    var ultimoLeido by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var mostrarSelectorLibros by remember { mutableStateOf(false) }
    var mostrarConfiguracion by remember { mutableStateOf(false) }
    
    // Cargar datos iniciales
    LaunchedEffect(Unit) {
        versiculoDelDia = BibliaDatabase.obtenerVersiculoDelDia()
        val ultimo = BibliaDatabase.obtenerUltimo()
        if (ultimo != null) {
            ultimoLeido = Pair(ultimo.libro, ultimo.capitulo)
            libroSeleccionado = ultimo.book_number
            capituloSeleccionado = ultimo.capitulo
        }
        favoritos = BibliaDatabase.obtenerFavs()
        bookmarks = BibliaDatabase.obtenerMarks()
    }
    
    // Cargar capítulo cuando cambia
    LaunchedEffect(libroSeleccionado, capituloSeleccionado) {
        if (pantallaActual == "lectura") {
            versiculos = BibliaDatabase.obtenerCapitulo(libroSeleccionado, capituloSeleccionado)
            BibliaDatabase.guardarUltimo(libroSeleccionado, capituloSeleccionado)
        }
    }
    
    // Cargar favoritos y bookmarks cuando cambia la pantalla
    LaunchedEffect(pantallaActual) {
        if (pantallaActual == "favoritos") {
            favoritos = BibliaDatabase.obtenerFavs()
        } else if (pantallaActual == "bookmarks") {
            bookmarks = BibliaDatabase.obtenerMarks()
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    when (pantallaActual) {
                        "inicio" -> Text("Biblia RV1960")
                        "lectura" -> {
                            val nombreLibro = BibliaDatabase.obtenerCapitulo(libroSeleccionado, 1).firstOrNull()?.libro ?: ""
                            Text("$nombreLibro $capituloSeleccionado")
                        }
                        "favoritos" -> Text("Favoritos")
                        "bookmarks" -> Text("Marcadores")
                        "busqueda" -> Text("Buscar")
                    }
                },
                actions = {
                    if (pantallaActual == "lectura") {
                        // Botón para marcar como favorito
                        IconButton(onClick = {
                            val esFav = BibliaDatabase.esFav(libroSeleccionado, capituloSeleccionado, 0)
                            if (esFav) {
                                BibliaDatabase.eliminarFav(libroSeleccionado, capituloSeleccionado, 0)
                            } else {
                                BibliaDatabase.agregarFav(libroSeleccionado, capituloSeleccionado, 0, true)
                            }
                            favoritos = BibliaDatabase.obtenerFavs()
                        }) {
                            val esFavorito = BibliaDatabase.esFav(libroSeleccionado, capituloSeleccionado, 0)
                            Icon(
                                if (esFavorito) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Favorito"
                            )
                        }
                        // Botón para agregar bookmark
                        IconButton(onClick = {
                            BibliaDatabase.agregarMark(libroSeleccionado, capituloSeleccionado, 1, "")
                            bookmarks = BibliaDatabase.obtenerMarks()
                        }) {
                            Icon(Icons.Filled.Bookmark, contentDescription = "Marcador")
                        }
                    }
                    // Botón de configuración
                    IconButton(onClick = { mostrarConfiguracion = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configuración")
                    }
                    // Botón de modo oscuro
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Tema"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Home, contentDescription = "Inicio") },
                    label = { Text("Inicio") },
                    selected = pantallaActual == "inicio",
                    onClick = { pantallaActual = "inicio" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.MenuBook, contentDescription = "Leer") },
                    label = { Text("Leer") },
                    selected = pantallaActual == "lectura",
                    onClick = { pantallaActual = "lectura" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Favorite, contentDescription = "Favoritos") },
                    label = { Text("Favoritos") },
                    selected = pantallaActual == "favoritos",
                    onClick = { pantallaActual = "favoritos" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Bookmark, contentDescription = "Marcadores") },
                    label = { Text("Marcadores") },
                    selected = pantallaActual == "bookmarks",
                    onClick = { pantallaActual = "bookmarks" }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Search, contentDescription = "Buscar") },
                    label = { Text("Buscar") },
                    selected = pantallaActual == "busqueda",
                    onClick = { pantallaActual = "busqueda" }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (pantallaActual) {
                "inicio" -> PantallaInicio(
                    versiculoDelDia = versiculoDelDia,
                    ultimoLeido = ultimoLeido,
                    onContinuarLeyendo = {
                        val ultimo = BibliaDatabase.obtenerUltimo()
                        if (ultimo != null) {
                            libroSeleccionado = ultimo.book_number
                            capituloSeleccionado = ultimo.capitulo
                            pantallaActual = "lectura"
                        }
                    },
                    onVerVersiculoDelDia = {
                        versiculoDelDia?.let {
                            libroSeleccionado = it.book_number
                            capituloSeleccionado = it.capitulo
                            pantallaActual = "lectura"
                        }
                    }
                )
                "lectura" -> PantallaLectura(
                    versiculos = versiculos,
                    tamanoLetra = tamanoLetra,
                    onSeleccionarLibro = { mostrarSelectorLibros = true },
                    onCambiarCapitulo = { nuevoCap ->
                        capituloSeleccionado = nuevoCap
                    }
                )
                "favoritos" -> PantallaFavoritos(
                    favoritos = favoritos,
                    tamanoLetra = tamanoLetra,
                    onEliminar = { fav ->
                        BibliaDatabase.eliminarFav(fav.book_number, fav.capitulo, fav.versiculo)
                        favoritos = BibliaDatabase.obtenerFavs()
                    },
                    onIrAVersiculo = { fav ->
                        libroSeleccionado = fav.book_number
                        capituloSeleccionado = fav.capitulo
                        pantallaActual = "lectura"
                    }
                )
                "bookmarks" -> PantallaBookmarks(
                    bookmarks = bookmarks,
                    tamanoLetra = tamanoLetra,
                    onEliminar = { mark ->
                        BibliaDatabase.eliminarMark(mark.id)
                        bookmarks = BibliaDatabase.obtenerMarks()
                    },
                    onIrAVersiculo = { mark ->
                        libroSeleccionado = mark.book_number
                        capituloSeleccionado = mark.capitulo
                        pantallaActual = "lectura"
                    }
                )
                "busqueda" -> PantallaBusqueda(
                    textoBusqueda = textoBusqueda,
                    onTextoChange = { 
                        textoBusqueda = it
                        if (it.length >= 3) {
                            resultadosBusqueda = BibliaDatabase.buscar(it)
                        }
                    },
                    resultados = resultadosBusqueda,
                    tamanoLetra = tamanoLetra,
                    onIrAVersiculo = { versiculo ->
                        libroSeleccionado = versiculo.book_number
                        capituloSeleccionado = versiculo.capitulo
                        pantallaActual = "lectura"
                    }
                )
            }
        }
    }
    
    // Diálogo de configuración
    if (mostrarConfiguracion) {
        DialogoConfiguracion(
            tamanoLetra = tamanoLetra,
            onTamanoChange = { tamanoLetra = it },
            onDismiss = { mostrarConfiguracion = false }
        )
    }
    
    // Selector de libros
    if (mostrarSelectorLibros) {
        SelectorLibros(
            onSeleccionar = { bookNum ->
                libroSeleccionado = bookNum
                capituloSeleccionado = 1
                mostrarSelectorLibros = false
            },
            onDismiss = { mostrarSelectorLibros = false }
        )
    }
}

@Composable
fun PantallaInicio(
    versiculoDelDia: Versiculo?,
    ultimoLeido: Pair<String, Int>?,
    onContinuarLeyendo: () -> Unit,
    onVerVersiculoDelDia: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Versículo del día
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onVerVersiculoDelDia() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Versículo del Día",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    versiculoDelDia?.let {
                        Text(
                            "${it.libro} ${it.capitulo}:${it.versiculo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            limpiarTextoStrong(it.texto),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
        
        // Continuar leyendo
        ultimoLeido?.let { (libro, cap) ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onContinuarLeyendo() },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Continuar Leyendo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "$libro $cap",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PantallaLectura(
    versiculos: List<Versiculo>,
    tamanoLetra: Float,
    onSeleccionarLibro: () -> Unit,
    onCambiarCapitulo: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Selector de capítulo
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onSeleccionarLibro) {
                Text("Cambiar Libro")
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { 
                    val capActual = versiculos.firstOrNull()?.capitulo ?: 1
                    if (capActual > 1) onCambiarCapitulo(capActual - 1)
                }) {
                    Icon(Icons.Filled.ArrowBack, "Anterior")
                }
                Text(
                    "Cap. ${versiculos.firstOrNull()?.capitulo ?: 1}",
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = {
                    val capActual = versiculos.firstOrNull()?.capitulo ?: 1
                    onCambiarCapitulo(capActual + 1)
                }) {
                    Icon(Icons.Filled.ArrowForward, "Siguiente")
                }
            }
        }
        
        // Lista de versículos
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
        ) {
            items(versiculos) { versiculo ->
                VersiculoItem(versiculo, tamanoLetra)
            }
        }
    }
}

@Composable
fun VersiculoItem(versiculo: Versiculo, tamanoLetra: Float) {
    var esFavorito by remember { mutableStateOf(false) }
    
    LaunchedEffect(versiculo) {
        esFavorito = BibliaDatabase.esFav(versiculo.book_number, versiculo.capitulo, versiculo.versiculo)
    }
    
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${versiculo.versiculo}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    limpiarTextoStrong(versiculo.texto),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = tamanoLetra.sp)
                )
            }
            IconButton(onClick = {
                if (esFavorito) {
                    BibliaDatabase.eliminarFav(versiculo.book_number, versiculo.capitulo, versiculo.versiculo)
                } else {
                    BibliaDatabase.agregarFav(versiculo.book_number, versiculo.capitulo, versiculo.versiculo, false)
                }
                esFavorito = !esFavorito
            }) {
                Icon(
                    if (esFavorito) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorito",
                    tint = if (esFavorito) Color.Red else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun PantallaFavoritos(
    favoritos: List<Favorito>,
    tamanoLetra: Float,
    onEliminar: (Favorito) -> Unit,
    onIrAVersiculo: (Favorito) -> Unit
) {
    if (favoritos.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No tienes favoritos aún", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(favoritos) { favorito ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onIrAVersiculo(favorito) },
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${favorito.libro} ${favorito.capitulo}${if (favorito.versiculo > 0) ":${favorito.versiculo}" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (favorito.texto.isNotEmpty()) {
                                Text(
                                    limpiarTextoStrong(favorito.texto),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = tamanoLetra.sp),
                                    maxLines = 3
                                )
                            }
                        }
                        IconButton(onClick = { onEliminar(favorito) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PantallaBookmarks(
    bookmarks: List<Bookmark>,
    tamanoLetra: Float,
    onEliminar: (Bookmark) -> Unit,
    onIrAVersiculo: (Bookmark) -> Unit
) {
    if (bookmarks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No tienes marcadores aún", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(bookmarks) { bookmark ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onIrAVersiculo(bookmark) },
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${bookmark.libro} ${bookmark.capitulo}:${bookmark.versiculo}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (bookmark.texto.isNotEmpty()) {
                                Text(
                                    limpiarTextoStrong(bookmark.texto),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = tamanoLetra.sp),
                                    maxLines = 3
                                )
                            }
                            if (bookmark.nota.isNotEmpty()) {
                                Text(
                                    "Nota: ${bookmark.nota}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(onClick = { onEliminar(bookmark) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PantallaBusqueda(
    textoBusqueda: String,
    onTextoChange: (String) -> Unit,
    resultados: List<Versiculo>,
    tamanoLetra: Float,
    onIrAVersiculo: (Versiculo) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = textoBusqueda,
            onValueChange = onTextoChange,
            label = { Text("Buscar en la Biblia...") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        
        Spacer(Modifier.height(16.dp))
        
        if (resultados.isEmpty() && textoBusqueda.length >= 3) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No se encontraron resultados", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(resultados) { versiculo ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onIrAVersiculo(versiculo) },
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "${versiculo.libro} ${versiculo.capitulo}:${versiculo.versiculo}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                limpiarTextoStrong(versiculo.texto),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = tamanoLetra.sp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DialogoConfiguracion(
    tamanoLetra: Float,
    onTamanoChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuración") },
        text = {
            Column {
                Text("Tamaño de letra: ${tamanoLetra.toInt()}sp")
                Slider(
                    value = tamanoLetra,
                    onValueChange = onTamanoChange,
                    valueRange = 12f..24f,
                    steps = 6
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun SelectorLibros(
    onSeleccionar: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Libros del Antiguo Testamento (1-39)
    val antiguoTestamento = listOf(
        1 to "Génesis", 2 to "Éxodo", 3 to "Levítico", 4 to "Números", 5 to "Deuteronomio",
        6 to "Josué", 7 to "Jueces", 8 to "Rut", 9 to "1 Samuel", 10 to "2 Samuel",
        11 to "1 Reyes", 12 to "2 Reyes", 13 to "1 Crónicas", 14 to "2 Crónicas", 15 to "Esdras",
        16 to "Nehemías", 17 to "Ester", 18 to "Job", 19 to "Salmos", 20 to "Proverbios",
        21 to "Eclesiastés", 22 to "Cantares", 23 to "Isaías", 24 to "Jeremías", 25 to "Lamentaciones",
        26 to "Ezequiel", 27 to "Daniel", 28 to "Oseas", 29 to "Joel", 30 to "Amós",
        31 to "Abdías", 32 to "Jonás", 33 to "Miqueas", 34 to "Nahúm", 35 to "Habacuc",
        36 to "Sofonías", 37 to "Hageo", 38 to "Zacarías", 39 to "Malaquías"
    )
    
    // Libros del Nuevo Testamento (40-66)
    val nuevoTestamento = listOf(
        40 to "Mateo", 41 to "Marcos", 42 to "Lucas", 43 to "Juan", 44 to "Hechos",
        45 to "Romanos", 46 to "1 Corintios", 47 to "2 Corintios", 48 to "Gálatas", 49 to "Efesios",
        50 to "Filipenses", 51 to "Colosenses", 52 to "1 Tesalonicenses", 53 to "2 Tesalonicenses",
        54 to "1 Timoteo", 55 to "2 Timoteo", 56 to "Tito", 57 to "Filemón", 58 to "Hebreos",
        59 to "Santiago", 60 to "1 Pedro", 61 to "2 Pedro", 62 to "1 Juan", 63 to "2 Juan",
        64 to "3 Juan", 65 to "Judas", 66 to "Apocalipsis"
    )
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar Libro") },
        text = {
            LazyColumn {
                item {
                    Text(
                        "Antiguo Testamento",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                items(antiguoTestamento) { (num, nombre) ->
                    Text(
                        nombre,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeleccionar(num) }
                            .padding(vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                item {
                    Text(
                        "Nuevo Testamento",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                items(nuevoTestamento) { (num, nombre) ->
                    Text(
                        nombre,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeleccionar(num) }
                            .padding(vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

// Función auxiliar para limpiar los tags Strong
fun limpiarTextoStrong(textoConStrong: String): String {
    return textoConStrong.replace(Regex("<S>\\d+</S>"), "").replace("  ", " ").trim()
}
