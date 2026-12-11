// AR Qal'a Hujumi — AR texnologiyasi asosidagi mobil o'yin (Angry Birds AR uslubida)
// Bajardi: Komilbekov Abdulloh
// Fan: Virtual va kengaytirilgan reallik (VR/AR), 2-amaliy topshiriq

package uz.komilbekov.argame

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================ RANGLAR ============================
val Orange = Color(0xFFFF7A1A)
val OrangeDark = Color(0xFFD9480F)
val Sky = Color(0xFF1E88E5)
val Night = Color(0xFF14213D)
val Leaf = Color(0xFF5CC94A)
val Gold = Color(0xFFFFC82E)
val Ink = Color(0xFF111111)
val Glass = Color(0xCC10141C)
val Cream = Color(0xFFFFF6E5)

// ============================ SOZLAMALAR VA NATIJALAR ============================
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("ar_qala", Context.MODE_PRIVATE)
    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) { sp.edit().putBoolean("sound", v).apply() }
    var vibration: Boolean
        get() = sp.getBoolean("vibration", true)
        set(v) { sp.edit().putBoolean("vibration", v).apply() }
    /** 0 — stol (kichik), 1 — o'rta, 2 — pol (katta). */
    var fieldSize: Int
        get() = sp.getInt("size", 1)
        set(v) { sp.edit().putInt("size", v).apply() }
    var difficulty: Int
        get() = sp.getInt("difficulty", 1)
        set(v) { sp.edit().putInt("difficulty", v).apply() }
    val unlocked get() = sp.getInt("unlocked", 1)
    fun best(level: Int) = sp.getInt("best_$level", 0)
    fun stars(level: Int) = sp.getInt("stars_$level", 0)
    val history: List<String>
        get() = sp.getString("history", "")!!.split(";").filter { it.isNotBlank() }

    fun saveResult(level: Int, score: Int, stars: Int, won: Boolean) {
        val e = sp.edit()
        if (won) {
            if (score > best(level)) e.putInt("best_$level", score)
            if (stars > stars(level)) e.putInt("stars_$level", stars)
            if (level + 2 > unlocked) e.putInt("unlocked", minOf(LEVELS.size, level + 2))
        }
        val date = SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date())
        val rec = listOf(level + 1, score, stars, if (won) 1 else 0, date).joinToString("|")
        e.putString("history", (listOf(rec) + history).take(10).joinToString(";"))
        e.apply()
    }

    fun reset() { sp.edit().clear().apply() }

    companion object {
        val SIZE_SCALE = floatArrayOf(0.5f, 1f, 1.6f)
        val SIZE_NAMES = listOf("Stol", "O‘rta", "Pol (katta)")
        val DIFF_NAMES = listOf("Oson", "O‘rta", "Qiyin")
    }
}

/** Ovoz effektlari (SoundPool, assets/sounds papkasidagi WAV fayllar). */
class Sfx(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = mutableMapOf<String, Int>()
    var enabled = true

    init {
        for (n in listOf("throw", "wood", "stone", "pop", "boom", "star", "win", "lose", "tick", "go", "hurt")) {
            runCatching { ids[n] = pool.load(context.assets.openFd("sounds/" + n + ".wav"), 1) }
        }
    }

    fun play(name: String) {
        if (!enabled) return
        ids[name]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }

    fun release() = pool.release()
}

@Suppress("DEPRECATION")
fun vibrate(context: Context, ms: Long) {
    runCatching {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        else v.vibrate(ms)
    }
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

/** Rasmni galereyaga (Pictures/AR Qala) saqlaydi. */
fun saveToGallery(context: Context, bitmap: Bitmap): Uri? {
    val name = "AR_Qala_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AR Qala")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        uri
    } else {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "AR Qala")
        dir.mkdirs()
        val file = File(dir, name)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        Uri.fromFile(file)
    }
}

@Composable
fun rememberAssetBitmap(path: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(path) {
        runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
    }
}

// ============================ ACTIVITY ============================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Orange, onPrimary = Color.White, secondary = Leaf, surface = Color.White,
                ),
            ) { App() }
        }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val sfx = remember { Sfx(context) }
    DisposableEffect(Unit) { onDispose { sfx.release() } }
    var screen by rememberSaveable { mutableStateOf("menu") }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }   // natijalar o'zgarganda qayta chizish

    if (screen != "menu") BackHandler { screen = if (screen == "game") "levels" else "menu" }
    when (screen) {
        "menu" -> MenuScreen(go = { screen = it })
        "levels" -> LevelsScreen(prefs, refresh, back = { screen = "menu" }) { level = it; screen = "game" }
        "settings" -> SettingsScreen(prefs, back = { screen = "menu"; refresh++ })
        "rules" -> RulesScreen(back = { screen = "menu" })
        "records" -> RecordsScreen(prefs, refresh, back = { screen = "menu" })
        "game" -> ArGameScreen(
            startLevel = level,
            prefs = prefs,
            sfx = sfx,
            onExit = { refresh++; screen = "levels" },
        )
    }
}

// ============================ UMUMIY KOMPONENTLAR ============================
@Composable
fun GameBackground(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Sky, Night)))
    ) { content() }
}

@Composable
fun TopBar(title: String, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Orqaga", tint = Color.White) }
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BigButton(text: String, icon: ImageVector, color: Color = Orange, textColor: Color = Color.White, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = textColor),
    ) {
        Icon(icon, null)
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StarsRow(n: Int, size: Int = 22, total: Int = 3) {
    Row {
        repeat(total) { i ->
            Icon(
                if (i < n) Icons.Filled.Star else Icons.Filled.StarBorder, null,
                tint = if (i < n) Gold else Color.White.copy(alpha = 0.5f), modifier = Modifier.size(size.dp),
            )
        }
    }
}

// ============================ BOSH MENYU ============================
@Composable
fun MenuScreen(go: (String) -> Unit) {
    var about by remember { mutableStateOf(false) }
    GameBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { about = true }) { Icon(Icons.Filled.Info, "Ilova haqida", tint = Color.White) }
            }
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(210.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)))
                rememberAssetBitmap("thumbs/crate.png")?.let {
                    Image(it, null, Modifier.size(110.dp).align(Alignment.BottomStart).padding(start = 4.dp))
                }
                rememberAssetBitmap("thumbs/monster.png")?.let { Image(it, null, Modifier.size(150.dp)) }
                rememberAssetBitmap("thumbs/ball.png")?.let {
                    Image(it, null, Modifier.size(52.dp).align(Alignment.TopEnd))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("AR Qal’a Hujumi", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
            Text(
                "Xonangizda qal’a quring va maxluqlarni to‘p bilan yengib chiqing!",
                color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            BigButton("O‘ynash", Icons.Filled.PlayArrow) { go("levels") }
            Spacer(Modifier.height(12.dp))
            BigButton("Qoidalar va obyektlar", Icons.Filled.Info, Color.White, Ink) { go("rules") }
            Spacer(Modifier.height(12.dp))
            BigButton("Natijalar jadvali", Icons.Filled.EmojiEvents, Gold, Ink) { go("records") }
            Spacer(Modifier.height(12.dp))
            BigButton("Sozlamalar", Icons.Filled.Settings, Color.White.copy(alpha = 0.2f)) { go("settings") }
            Spacer(Modifier.height(24.dp))
            Text("Bajardi: Komilbekov Abdulloh", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
    }
    if (about) {
        AlertDialog(
            onDismissRequest = { about = false },
            confirmButton = { TextButton(onClick = { about = false }) { Text("Yopish") } },
            title = { Text("AR Qal’a Hujumi") },
            text = {
                Text(
                    "Angry Birds AR va Pokémon GO uslubidagi kengaytirilgan reallik (AR) o‘yini.\n\n" +
                        "Texnologiyalar: Kotlin, Jetpack Compose, Google ARCore, SceneView (Filament), " +
                        "glTF/GLB 3D-modellar, SoundPool.\n\n" +
                        "Fan: Virtual va kengaytirilgan reallik (VR/AR), 2-amaliy topshiriq.\n" +
                        "Bajardi: Komilbekov Abdulloh"
                )
            },
        )
    }
}

// ============================ DARAJA TANLASH ============================
@Composable
fun LevelsScreen(prefs: Prefs, refresh: Int, back: () -> Unit, play: (Int) -> Unit) {
    val unlocked = remember(refresh) { prefs.unlocked }
    GameBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            TopBar("Darajani tanlang", back)
            LEVELS.forEachIndexed { i, def ->
                val open = i < unlocked
                val thumb = when (i) { 0 -> "thumbs/monster.png"; 1 -> "thumbs/tnt.png"; else -> "thumbs/boss.png" }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (open) Color.White else Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        .clickable(enabled = open) { play(i) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(78.dp).clip(RoundedCornerShape(16.dp)).background(Cream),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (open) rememberAssetBitmap(thumb)?.let { Image(it, null, Modifier.fillMaxSize().padding(6.dp)) }
                            else Icon(Icons.Filled.Lock, "Yopiq", tint = Color.Gray, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(def.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (open) Ink else Color.White)
                            Text(def.subtitle, fontSize = 13.sp, color = if (open) Color.Gray else Color.White.copy(alpha = 0.7f))
                            Text(
                                "To‘plar: " + def.shots + " · Vaqt: " + def.time + " s",
                                fontSize = 12.sp, color = if (open) Sky else Color.White.copy(alpha = 0.7f),
                            )
                            Spacer(Modifier.height(4.dp))
                            if (open) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.background(Night, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                        StarsRow(prefs.stars(i), 16)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text("Rekord: " + prefs.best(i), fontSize = 12.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                                }
                            } else Text("Oldingi darajani yuting", fontSize = 12.sp, color = Color.White)
                        }
                        if (open) Icon(Icons.Filled.PlayArrow, "O‘ynash", tint = Orange, modifier = Modifier.size(36.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Maslahat: maydonni tekis, yaxshi yoritilgan polga yoki stolga qo‘ying. Maydon o‘lchamini sozlamalarda o‘zgartirish mumkin.",
                color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ============================ SOZLAMALAR ============================
@Composable
fun SettingsScreen(prefs: Prefs, back: () -> Unit) {
    var sound by remember { mutableStateOf(prefs.sound) }
    var vib by remember { mutableStateOf(prefs.vibration) }
    var size by remember { mutableIntStateOf(prefs.fieldSize) }
    var diff by remember { mutableIntStateOf(prefs.difficulty) }
    var confirmReset by remember { mutableStateOf(false) }
    val context = LocalContext.current
    GameBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            TopBar("Sozlamalar", back)
            SettingCard {
                ToggleRow("Ovoz effektlari", sound) { sound = it; prefs.sound = it }
                ToggleRow("Tebranish (vibratsiya)", vib) { vib = it; prefs.vibration = it }
            }
            SettingCard {
                Text("O‘yin maydoni o‘lchami", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Stol ustida — «Stol», keng xonada — «Pol»", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Segmented(Prefs.SIZE_NAMES, size) { size = it; prefs.fieldSize = it }
            }
            SettingCard {
                Text("Qiyinlik darajasi", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("To‘plar soni, vaqt va maxluqlar tezligiga ta’sir qiladi", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Segmented(Prefs.DIFF_NAMES, diff) { diff = it; prefs.difficulty = it }
            }
            SettingCard {
                Text("Natijalarni tozalash", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Rekordlar va ochilgan darajalar o‘chiriladi", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { confirmReset = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                ) { Text("Tozalash") }
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Natijalarni tozalash") },
            text = { Text("Barcha rekordlar o‘chirilsinmi?") },
            confirmButton = {
                TextButton(onClick = {
                    prefs.reset(); sound = true; vib = true; size = 1; diff = 1
                    confirmReset = false; toast(context, "Natijalar tozalandi")
                }) { Text("Ha") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Yo‘q") } },
        )
    }
}

@Composable
fun SettingCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun ToggleRow(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Orange))
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFF0F0F0))) {
        options.forEachIndexed { i, s ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (i == selected) Orange else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(s, color = if (i == selected) Color.White else Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

// ============================ QOIDALAR ============================
@Composable
fun RulesScreen(back: () -> Unit) {
    GameBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            TopBar("Qoidalar", back)
            SettingCard {
                Text("Qanday o‘ynaladi", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                listOf(
                    "Telefonni sekin aylantirib, pol yoki stolni skanerlang.",
                    "Tekislikka teging — o‘sha joyda o‘yin maydoni (qal’a) paydo bo‘ladi.",
                    "3-2-1 sanoqdan so‘ng ekranning istalgan joyiga teging — to‘p o‘sha tomonga uchadi.",
                    "Telefonni maydon atrofida aylantirib, qulay burchakdan nishonga oling.",
                    "Barcha maxluqlarni yo‘q qiling — vaqt va to‘plar tugamasidan oldin!",
                ).forEachIndexed { i, s ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(Orange), contentAlignment = Alignment.Center) {
                            Text((i + 1).toString(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(s, fontSize = 14.sp)
                    }
                }
            }
            SettingCard {
                Text("O‘yin obyektlari", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                listOf(
                    Triple("thumbs/ball.png", "To‘p (snaryad)", "O‘yinchi otadigan to‘p. Har darajada soni cheklangan."),
                    Triple("thumbs/monster.png", "Yashil maxluq — nishon", "Tegsa yoki yiqilsa yo‘q bo‘ladi: +100 ball."),
                    Triple("thumbs/boss.png", "Boss maxluq", "2 marta urish kerak. Yengilsa +300 ball."),
                    Triple("thumbs/crate.png", "Yog‘och quti — to‘siq", "Urilsa uchib ketadi, ustidagilar qulaydi: +10."),
                    Triple("thumbs/stone.png", "Tosh devor — to‘siq", "Mustahkam, to‘pni qaytaradi. Faqat portlash siljitadi."),
                    Triple("thumbs/tnt.png", "TNT bochka", "Portlaydi va atrofdagilarni yo‘q qiladi: +30."),
                    Triple("thumbs/star.png", "Oltin yulduz — bonus", "+50 ball va +5 soniya vaqt."),
                ).forEach { (img, title, desc) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Cream), contentAlignment = Alignment.Center) {
                            rememberAssetBitmap(img)?.let { Image(it, null, Modifier.fillMaxSize().padding(4.dp)) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(desc, color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }
            }
            SettingCard {
                Text("Ball hisobi", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "G‘alabada bonus: qolgan har bir to‘p uchun +50, har bir soniya uchun +5.\n" +
                        "★★★ — to‘plarning yarmidan ko‘pi qolsa, ★★ — kamida bitta qolsa, ★ — g‘alaba.",
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ============================ NATIJALAR ============================
@Composable
fun RecordsScreen(prefs: Prefs, refresh: Int, back: () -> Unit) {
    val history = remember(refresh) { prefs.history }
    GameBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            TopBar("Natijalar jadvali", back)
            SettingCard {
                Text("Rekordlar", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                var total = 0
                LEVELS.forEachIndexed { i, def ->
                    total += prefs.best(i)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(def.title, modifier = Modifier.weight(1f), fontSize = 15.sp)
                        Row(Modifier.background(Night, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            StarsRow(prefs.stars(i), 16)
                        }
                        Text(prefs.best(i).toString(), modifier = Modifier.width(70.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("Jami", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(total.toString(), fontWeight = FontWeight.Black, color = Orange, fontSize = 18.sp)
                }
            }
            SettingCard {
                Text("So‘nggi o‘yinlar", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                if (history.isEmpty()) Text("Hali o‘yin o‘ynalmagan", color = Color.Gray)
                history.forEach { rec ->
                    val p = rec.split("|")
                    if (p.size >= 5) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p[4], color = Color.Gray, fontSize = 12.sp, modifier = Modifier.width(78.dp))
                            Text(p[0] + "-daraja", modifier = Modifier.weight(1f), fontSize = 14.sp)
                            Text(
                                if (p[3] == "1") "G‘alaba" else "Mag‘lubiyat",
                                color = if (p[3] == "1") Color(0xFF2E7D32) else Color(0xFFC62828),
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                            Text(p[1], modifier = Modifier.width(60.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun Chip(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Glass)
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
