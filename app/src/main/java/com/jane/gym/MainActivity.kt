package com.jane.gym

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

val Lilac = Color(0xFFB388FF)
val Pale = Color(0xFFE6D6FF)
val Deep = Color(0xFF2A0A5E)
val Anton = FontFamily(Font(R.font.anton))

class MainActivity : ComponentActivity() {
    private val vm get() = (application as GymApp).workout
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Lilac, onPrimary = Deep, background = Color.Black)) { App(vm) { finish(); vm.history.clear(); vm.saved.clear() } }
        }
    }
}

@Composable
fun T(t: String, size: Int = 20, color: Color = Pale, modifier: Modifier = Modifier) =
    Text(t, modifier, color, style = TextStyle(fontFamily = Anton, fontSize = size.sp,
        lineHeight = (size * 1.25).sp, textAlign = TextAlign.Center))

@Composable
fun Big(t: String, modifier: Modifier, color: Color = Lilac, size: Int = 44, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().padding(8.dp), enabled, RoundedCornerShape(28.dp),
        ButtonDefaults.buttonColors(containerColor = color)) { T(t, size, Deep) }

@Composable
fun Ask(title: String, msg: String, yes: String, no: String, onNo: () -> Unit, onYes: () -> Unit) =
    AlertDialog(onDismissRequest = onNo, title = { T(title, 28) }, text = { T(msg, 18) },
        confirmButton = { TextButton(onYes) { T(yes, 24, Lilac) } },
        dismissButton = { TextButton(onNo) { T(no, 24, Lilac) } })

@Composable
fun App(vm: Workout, exit: () -> Unit) {
    var tab by remember { mutableIntStateOf(if (vm.complex) 1 else 0) }
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var remind by remember { mutableStateOf(false) }
    val active = vm.phase != Phase.SETUP
    val unsaved = vm.history.any { it.n !in vm.saved }
    fun end() { vm.finish(); tab = 2; remind = true }

    BackHandler { if (active) confirmEnd = true else if (unsaved) confirmExit = true else exit() }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (active) TextButton({ confirmEnd = true }) { T("✕ TERMINAR", 14, Lilac) }
            T("JaneThePro", 26, Lilac)
            if (active) T("TOTAL ${fmt(vm.now - vm.start)}", 16)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab == 2) Report(vm)
            else if (!active) Setup(vm)
            else Training(vm, ::end)
        }
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            listOf("SENCILLO", "COMPLEX", "REPORTE").forEachIndexed { i, name ->
                val locked = active && i < 2 && (i == 1) != vm.complex
                TextButton({ tab = i; if (i < 2) vm.complex = i == 1 }, Modifier.weight(1f).fillMaxHeight(), !locked) {
                    T(name, 18, if (locked) Color.DarkGray else if (tab == i) Lilac else Color.Gray)
                }
            }
        }
    }
    if (confirmEnd) Ask("¿TERMINAR YA?",
        if (vm.complex) "Lo que configuraste es tu MÍNIMO. ¿Seguro que cortas la rutina?" else "Se cerrará este entrenamiento.",
        "SÍ", "NO", { confirmEnd = false }) { confirmEnd = false; end() }
    if (confirmExit) Ask("¿SALIR SIN GUARDAR?", "Los datos se borran al cerrar. Descarga tu reporte como imagen.",
        "SALIR", "VOLVER", { confirmExit = false; tab = 2 }) { exit() }
    if (remind) Ask("¡BIEN HECHO!", "Descarga tu reporte como imagen: al cerrar la app se pierde.",
        "OK", "", { remind = false }) { remind = false }
}

@Composable
fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Big("−", Modifier.width(88.dp).height(72.dp), Pale, 32, onClick = minus)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            T(label, 14, Lilac); T(value, 32)
        }
        Big("+", Modifier.width(88.dp).height(72.dp), Pale, 32, onClick = plus)
    }
}

@Composable
fun Setup(vm: Workout) = Column(Modifier.fillMaxSize().padding(8.dp)) {
    val valid = !vm.complex || vm.guideMs() > 0
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        if (vm.complex) {
            T("ESTO ES TU MÍNIMO. SUPÉRALO.", 22, Lilac, Modifier.fillMaxWidth())
            Stepper("EJERCICIOS", "${vm.exercises}", { if (vm.exercises > 1) vm.exercises-- }) { vm.exercises++ }
            Stepper("SERIES POR EJERCICIO", "${vm.sets}", { if (vm.sets > 1) vm.sets-- }) { vm.sets++ }
            Stepper("MINUTOS POR EJERCICIO", "${vm.exMin}", { if (vm.exMin > 1) vm.exMin-- }) { vm.exMin++ }
        }
        Stepper("DESCANSO (MIN:SEG)", fmt(vm.restSec * 1000L), { if (vm.restSec > 15) vm.restSec -= 15 }) { vm.restSec += 15 }
        if (vm.complex) {
            T(if (valid) "GUÍA: ${fmt(vm.guideMs())} POR SERIE" else "EL DESCANSO NO CABE EN ESE TIEMPO",
                18, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().clickable { vm.withCardio = !vm.withCardio }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Checkbox(vm.withCardio, null); Spacer(Modifier.width(16.dp)); T("CARDIO AL FINAL", 24)
            }
        }
    }
    Big("EMPEZAR\nENTRENAMIENTO", Modifier.height(180.dp), enabled = valid) { vm.startSet() }
}

@Composable
fun Training(vm: Workout, end: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val p = vm.phase
    val elapsed = vm.now - vm.mark
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        T(if (p == Phase.CARDIO) "CARDIO" else if (p == Phase.DONE) "MÍNIMO CUMPLIDO" else
            if (vm.complex) "EJERCICIO ${vm.ex}/${vm.exercises} · SERIE ${vm.set}/${vm.sets}" else "SERIE ${vm.set}", 22, Lilac)
        T(fmt(when (p) {
            Phase.WORK, Phase.CARDIO -> elapsed
            Phase.REST -> (vm.restSec * 1000L - elapsed + 999).coerceAtLeast(0)
            else -> 0L
        }), 110)
        T(if (p == Phase.REST) "DESCANSO" else if (p == Phase.WORK && vm.complex) "GUÍA ${fmt(vm.guideMs())}" else "", 18)
    }
    Column(Modifier.weight(2f)) {
        val more = vm.complex && (p == Phase.REST || p == Phase.READY) && vm.set == 1 && vm.ex > 1
        if (more) Big("+ SERIE EXTRA AL ANTERIOR", Modifier.height(72.dp), Pale, 20) { vm.extraSet() }
        Row(Modifier.weight(1f)) {
            if (!vm.complex) OutlinedButton(end, Modifier.align(Alignment.CenterVertically).width(72.dp).padding(start = 4.dp),
                contentPadding = PaddingValues(4.dp)) { T("FIN", 14, Lilac) }
            val full = Modifier.fillMaxSize()
            Box(Modifier.weight(1f)) {
                when (p) {
                    Phase.WORK -> Big(if (vm.complex && vm.ex == vm.exercises && vm.set >= vm.sets) "TERMINAR\nÚLTIMA SERIE" else "DESCANSO", full) { vm.endSet() }
                    Phase.REST -> Big("EMPEZAR SERIE\n(saltar descanso)", full, Pale, 30) { vm.startSet() }
                    Phase.READY -> Big("EMPEZAR\nSERIE", full) { vm.startSet() }
                    Phase.CARDIO -> Big("FINALIZAR", full) { end() }
                    else -> Column(full) {
                        Big("+1 SERIE", Modifier.weight(1f), Pale) { vm.extraSet() }
                        Big("+1 EJERCICIO", Modifier.weight(1f), Pale) { vm.extraExercise() }
                        if (vm.withCardio) Big("EMPEZAR CARDIO", Modifier.weight(1.5f), size = 36) { vm.startCardio() }
                        else Big("FINALIZAR", Modifier.weight(1.5f)) { end() }
                    }
                }
            }
        }
    }
}

@Composable
fun Report(vm: Workout) {
    if (vm.history.isEmpty()) return Box(Modifier.fillMaxSize(), Alignment.Center) { T("AÚN NO HAY ENTRENAMIENTOS.\n¡VE POR EL PRIMERO!", 26) }
    val c = LocalContext.current
    var pick by remember(vm.history.size) { mutableIntStateOf(vm.history.lastIndex) }
    val bmp = remember(pick, vm.history.size) { render(c, vm.history, pick) }
    val s = vm.history[pick]
    Column(Modifier.fillMaxSize()) {
        T("Los datos se borran al cerrar la app", 14, Lilac, Modifier.fillMaxWidth())
        Image(bmp.asImageBitmap(), "Reporte del entrenamiento",
            Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth(), contentScale = ContentScale.FillWidth)
        if (vm.history.size > 1) Big("OTRA SESIÓN", Modifier.height(64.dp), Pale, 20) { pick = (pick + 1) % vm.history.size }
        Big(if (s.n in vm.saved) "IMAGEN GUARDADA ✓" else "DESCARGAR IMAGEN", Modifier.height(88.dp), size = 26) {
            val ok = save(c, bmp)
            if (ok) vm.saved.add(s.n)
            Toast.makeText(c, if (ok) "Guardada en Galería/JaneThePro" else "No se pudo guardar", Toast.LENGTH_SHORT).show()
        }
    }
}
