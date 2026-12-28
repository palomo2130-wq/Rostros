package com.henry.rostros

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(1) } // 1 = Reconocer, 0 = Registrar, 2 = Personas
    var permiso by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permiso = it }

    LaunchedEffect(Unit) { if (!permiso) launcher.launch(Manifest.permission.CAMERA) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rostros", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF2E4A32), titleContentColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.PersonAdd, null) }, label = { Text("Registrar") })
                NavigationBarItem(tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Face, null) }, label = { Text("Reconocer") })
                NavigationBarItem(tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.People, null) }, label = { Text("Personas") })
            }
        }
    ) { pad ->
        if (!permiso) {
            Column(Modifier.padding(pad).fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Se necesita la cámara para registrar y reconocer rostros.", modifier = Modifier.padding(24.dp))
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Dar permiso") }
            }
        } else {
            when (tab) {
                0 -> RegistrarScreen(vm, Modifier.padding(pad))
                1 -> ReconocerScreen(vm, Modifier.padding(pad))
                2 -> PersonasScreen(vm, Modifier.padding(pad))
            }
        }
    }
}

@Composable
fun CameraPreviewBox(
    modifier: Modifier = Modifier,
    onFrame: (ImageProxy) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalContext.current as LifecycleOwner
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black),
        factory = { ctx ->
            val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val provider = ProcessCameraProvider.getInstance(ctx).get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build().also { it.setAnalyzer(executor, onFrame) }
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
            view
        }
    )
}

@Composable
fun ReconocerScreen(vm: MainViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    val engine = remember { FaceEngine(ctx) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    var resultado by remember { mutableStateOf<FaceEngine.Recognized?>(null) }
    var ultimo by remember { mutableStateOf(0L) }

    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Apunta la cámara a una persona registrada", style = MaterialTheme.typography.titleMedium)
        CameraPreviewBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).weight(1f),
            onFrame = { proxy ->
                try {
                    engine.detectAndEmbed(proxy) { samples ->
                        val s = samples.maxByOrNull { it.box.width() * it.box.height() }
                        if (s != null) {
                            val p = vm.identificar(s.embedding)
                            val now = System.currentTimeMillis()
                            if (now - ultimo > 400 || resultado?.name != p?.nombre) {
                                ultimo = now
                                resultado = FaceEngine.Recognized(p?.nombre, p?.contacto, s.box)
                            }
                        } else if (resultado != null && System.currentTimeMillis() - ultimo > 1500) {
                            resultado = null
                        }
                    }
                } finally { proxy.close() }
            }
        )
        Card(colors = CardDefaults.cardColors(containerColor = if (resultado?.name != null) Color(0xFF2E4A32) else Color(0xFF5A3A2E))) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                val r = resultado
                Text(
                    if (r == null) "Buscando rostro…" else if (r.name != null) "✅ ${r.name}" else "⚠️ Desconocido",
                    color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall
                )
                if (r?.contact?.isNotBlank() == true) Text(r.contact, color = Color(0xFFDDE8DC))
                Text("Solo se compara con las personas que tú registraste. Nada sale del teléfono.",
                    color = Color(0xFFDDE8DC), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun RegistrarScreen(vm: MainViewModel, modifier: Modifier) {
    val ctx = LocalContext.current
    val engine = remember { FaceEngine(ctx) }
    val scope = rememberCoroutineScope()
    var nombre by remember { mutableStateOf("") }
    var contacto by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var capturando by remember { mutableStateOf(false) }
    var ultimoFrame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    DisposableEffect(Unit) { onDispose { engine.close() } }

    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Registrar una persona", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("La persona debe estar de frente y con buena luz. Solo se guarda un vector numérico, nunca una foto.",
            style = MaterialTheme.typography.bodySmall)
        CameraPreviewBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).weight(1f),
            onFrame = { proxy ->
                val bmp = proxy.toBitmap()
                val rot = proxy.imageInfo.rotationDegrees
                proxy.close()
                if (bmp != null) ultimoFrame = if (rot == 0) bmp else
                    android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height,
                        android.graphics.Matrix().apply { postRotate(rot.toFloat()) }, true)
            }
        )
        OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(contacto, { contacto = it }, label = { Text("Contacto o red social (opcional, lo escribe la persona)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            enabled = nombre.isNotBlank() && !capturando && ultimoFrame != null,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                capturando = true
                val bmp = ultimoFrame
                scope.launch(kotlinx.coroutines.Dispatchers.Default) {
                    val emb = if (bmp != null) engine.embedFromBitmap(bmp) else null
                    val res = if (emb != null) vm.registrar(nombre, contacto, emb) else Result.failure(IllegalStateException("No se detectó un rostro"))
                    capturando = false
                    mensaje = if (res.isSuccess) "✅ Registrado: $nombre" else "❌ No se pudo detectar el rostro. Intenta de nuevo."
                    if (res.isSuccess) { nombre = ""; contacto = "" }
                }
            }
        ) { Text(if (capturando) "Capturando…" else "Registrar rostro") }
        if (mensaje.isNotBlank()) Text(mensaje, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun PersonasScreen(vm: MainViewModel, modifier: Modifier) {
    val lista by vm.personas.collectAsState()
    var confirmar by remember { mutableStateOf(false) }
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Personas registradas (${lista.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (lista.isNotEmpty()) TextButton(onClick = { confirmar = true }) { Text("Borrar todas", color = Color.Red) }
        }
        if (confirmar) {
            AlertDialog(onDismissRequest = { confirmar = false },
                title = { Text("¿Borrar todos los rostros?") },
                text = { Text("Se eliminarán todas las plantillas guardadas en este dispositivo. No se puede deshacer.") },
                confirmButton = { TextButton(onClick = { vm.borrarTodas(); confirmar = false }) { Text("Sí, borrar", color = Color.Red) } },
                dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } })
        }
        if (lista.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Aún no hay personas registradas.\nVe a «Registrar» para empezar.", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lista, key = { it.id }) { p ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(p.nombre, fontWeight = FontWeight.Bold)
                                if (p.contacto.isNotBlank()) Text(p.contacto, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.borrar(p) }) { Icon(Icons.Default.Delete, "Borrar", tint = Color.Red) }
                        }
                    }
                }
            }
        }
    }
}
