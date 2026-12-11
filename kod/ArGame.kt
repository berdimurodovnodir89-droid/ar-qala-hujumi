// AR Qal'a Hujumi — AR o'yin ekrani (kamera, tekislik, maydon, HUD, natija)
package uz.komilbekov.argame

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.Matrix
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.placementHit
import io.github.sceneview.capture.rememberSceneRecorder
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberOnGestureListener
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Kameraning so'nggi holati (har kadrda yangilanadi). */
private class CamState {
    var pose: Pose? = null
    val vp = FloatArray(16)
    val invVp = FloatArray(16)
    var valid = false
}

@Composable
fun ArGameScreen(startLevel: Int, prefs: Prefs, sfx: Sfx, onExit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val recorder = rememberSceneRecorder()

    sfx.enabled = prefs.sound
    val vibOn = prefs.vibration
    val game = remember {
        Game(
            sfx = { sfx.play(it) },
            vibrate = { if (vibOn) vibrate(context, it) },
            onFinished = { l, s, st, won -> prefs.saveResult(l, s, st, won) },
        )
    }
    val sizeScale = Prefs.SIZE_SCALE[prefs.fieldSize.coerceIn(0, 2)]
    val difficulty = prefs.difficulty
    LaunchedEffect(Unit) { game.load(startLevel, sizeScale, difficulty) }

    var anchor by remember { mutableStateOf<Anchor?>(null) }
    val session = remember { arrayOfNulls<Session>(1) }
    val frameRef = remember { arrayOfNulls<Frame>(1) }
    val cam = remember { CamState() }
    var viewW by remember { mutableStateOf(1) }
    var viewH by remember { mutableStateOf(1) }
    var trackingMsg by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf(false) }

    // O'yin sikli — har kadrda fizika va animatsiya
    LaunchedEffect(game) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) game.update((now - last) / 1_000_000_000f)
                last = now
            }
        }
    }

    fun placeField(e: android.view.MotionEvent) {
        val frame = frameRef[0] ?: return
        val s = session[0] ?: return
        val hit = placementHit(frame, frame.hitTest(e), false)
        if (hit == null) { toast(context, "Tekislik topilmadi — nuqtali sirtga teging"); return }
        val hp = hit.hitPose
        val cp = frame.camera.pose
        val yaw = atan2(cp.tx() - hp.tx(), cp.tz() - hp.tz())   // maydon old tomoni o'yinchiga qaraydi
        val pose = Pose(floatArrayOf(hp.tx(), hp.ty(), hp.tz()), floatArrayOf(0f, sin(yaw / 2f), 0f, cos(yaw / 2f)))
        val a = runCatching { s.createAnchor(pose) }.getOrNull() ?: return
        anchor?.detach()
        anchor = a
        game.startCountdown()
    }

    fun shoot(x: Float, y: Float) {
        val a = anchor ?: return
        if (!cam.valid) return
        val nx = 2f * x / viewW - 1f
        val ny = 1f - 2f * y / viewH
        fun unproject(z: Float): FloatArray {
            val out = FloatArray(4)
            Matrix.multiplyMV(out, 0, cam.invVp, 0, floatArrayOf(nx, ny, z, 1f), 0)
            return floatArrayOf(out[0] / out[3], out[1] / out[3], out[2] / out[3])
        }
        val near = unproject(-1f)
        val far = unproject(1f)
        val dirW = floatArrayOf(far[0] - near[0], far[1] - near[1], far[2] - near[2])
        val camPose = cam.pose ?: return
        val inv = a.pose.inverse()
        val o = inv.transformPoint(floatArrayOf(camPose.tx(), camPose.ty(), camPose.tz()))
        val d = inv.rotateVector(dirW)
        game.throwBall(V3(o[0], o[1], o[2]), V3(d[0], d[1], d[2]))
    }

    fun screenshot() {
        scope.launch {
            val shot = recorder.takePhoto()
            if (shot == null) { toast(context, "Rasm olinmadi, qayta urinib ko‘ring"); return@launch }
            flash = true
            val bmp = annotate(shot, game)
            val uri = runCatching { saveToGallery(context, bmp) }.getOrNull()
            toast(context, if (uri != null) "Skrinshot saqlandi (Pictures/AR Qala)" else "Saqlab bo‘lmadi")
            kotlinx.coroutines.delay(160)
            flash = false
        }
    }

    val phase = game.phase
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onSizeChanged { viewW = it.width.coerceAtLeast(1); viewH = it.height.coerceAtLeast(1) }
    ) {
        ARSceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL,
            planeRenderer = anchor == null,
            surfaceMirrorer = recorder.surfaceMirrorer,
            onSessionUpdated = { s, frame ->
                session[0] = s
                frameRef[0] = frame
                val c = frame.camera
                if (c.trackingState == TrackingState.TRACKING) {
                    val proj = FloatArray(16); val view = FloatArray(16)
                    c.getProjectionMatrix(proj, 0, 0.05f, 50f)
                    c.getViewMatrix(view, 0)
                    Matrix.multiplyMM(cam.vp, 0, proj, 0, view, 0)
                    cam.valid = Matrix.invertM(cam.invVp, 0, cam.vp, 0)
                    cam.pose = c.pose
                } else cam.valid = false
                if (game.phase == Phase.SCAN) {
                    val found = s.getAllTrackables(Plane::class.java).any {
                        it.trackingState == TrackingState.TRACKING && it.type == Plane.Type.HORIZONTAL_UPWARD_FACING
                    }
                    if (found) game.phase = Phase.PLACE
                }
            },
            onTrackingFailureChanged = { reason ->
                trackingMsg = when (reason) {
                    null, TrackingFailureReason.NONE -> null
                    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Yorug‘lik yetarli emas — xonani yoriting"
                    TrackingFailureReason.EXCESSIVE_MOTION -> "Telefonni sekinroq harakatlantiring"
                    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Sirtda naqsh kam — boshqa joyga qarating"
                    TrackingFailureReason.CAMERA_UNAVAILABLE -> "Kamera band"
                    else -> "Kuzatuv yo‘qoldi — telefonni sekin aylantiring"
                }
            },
            onGestureListener = rememberOnGestureListener(
                onSingleTapUp = { e, _ ->
                    when (game.phase) {
                        Phase.SCAN, Phase.PLACE -> placeField(e)
                        Phase.PLAY -> shoot(e.x, e.y)
                        else -> {}
                    }
                },
            ),
        ) {
            anchor?.let { a ->
                AnchorNode(anchor = a) {
                    val s = game.S
                    rememberModelInstance(modelLoader, "models/platform.glb")?.let {
                        ModelNode(modelInstance = it, scale = Scale(s))
                    }
                    game.objs.forEach { o ->
                        key(game.levelSerial, o.id) {
                            if (o.shown) {
                                rememberModelInstance(modelLoader, o.kind.model)?.let { inst ->
                                    val ms = o.modelScale
                                    val v = o.vis
                                    ModelNode(
                                        modelInstance = inst,
                                        autoAnimate = false,
                                        position = Position(o.pos.x, o.pos.y + o.bob, o.pos.z),
                                        rotation = Rotation(o.rot.x, o.rot.y, o.rot.z),
                                        scale = Scale(ms.x * v.x, ms.y * v.y, ms.z * v.z),
                                    )
                                }
                            }
                        }
                    }
                    val bp = game.ballPos
                    rememberModelInstance(modelLoader, "models/ball.glb")?.let {
                        ModelNode(
                            modelInstance = it,
                            autoAnimate = false,
                            position = if (bp != null) Position(bp.x, bp.y, bp.z) else Position(0f, -5f, 0f),
                            rotation = Rotation(game.ballRot.x, 0f, 0f),
                            scale = Scale(s),
                            isVisible = bp != null,
                        )
                    }
                    game.booms.forEach { b ->
                        key(b.id) {
                            if (b.shown) {
                                rememberModelInstance(modelLoader, "models/explosion.glb")?.let {
                                    ModelNode(
                                        modelInstance = it,
                                        autoAnimate = false,
                                        position = Position(b.pos.x, b.pos.y, b.pos.z),
                                        scale = Scale(b.scale),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (flash) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.7f)))

        // ---------------- HUD ----------------
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(
                    if (phase == Phase.PAUSE) Icons.Filled.PlayArrow else Icons.Filled.Pause, "Pauza",
                ) { if (phase == Phase.PAUSE) game.resume() else if (phase == Phase.PLAY) game.pause() }
                Spacer(Modifier.width(8.dp))
                Chip(Modifier.weight(1f)) {
                    Text(game.level.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Chip {
                    Text(game.score.toString(), color = Gold, fontWeight = FontWeight.Black, fontSize = 20.sp)
                }
            }
            if (anchor != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Timer, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            val tl = game.timeLeft.toInt()
                            Text(
                                (tl / 60).toString() + ":" + (tl % 60).toString().padStart(2, '0'),
                                color = if (tl <= 10) Color(0xFFFF6B6B) else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Chip {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            repeat(game.maxShots) { i ->
                                Box(
                                    Modifier.padding(horizontal = 1.dp).size(11.dp).clip(CircleShape)
                                        .background(if (i < game.shots) Color(0xFFE53935) else Color.White.copy(alpha = 0.25f))
                                )
                            }
                        }
                    }
                    Chip {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            rememberAssetBitmap("thumbs/monster.png")?.let { Image(it, null, Modifier.size(20.dp)) }
                            Spacer(Modifier.width(4.dp))
                            Text(game.monstersLeft.toString() + "/" + game.monstersTotal, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val hint = trackingMsg ?: when (phase) {
                Phase.SCAN -> "Telefonni sekin aylantirib, pol yoki stolni skanerlang"
                Phase.PLACE -> "Tekislikka teging — o‘yin maydoni joylashadi"
                else -> null
            }
            hint?.let {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (trackingMsg != null) Color(0xE6B3261E) else Glass,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        it, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Nishon (markaz)
        if (phase == Phase.PLAY) {
            Box(
                Modifier.align(Alignment.Center).size(34.dp).border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFE53935))) }
        }

        // Hodisa xabari
        AnimatedVisibility(
            visible = game.message != null && (phase == Phase.PLAY || phase == Phase.COUNTDOWN),
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center).padding(top = 140.dp),
        ) {
            Surface(shape = RoundedCornerShape(16.dp), color = Gold) {
                Text(
                    game.message ?: "", color = Ink, fontWeight = FontWeight.Black, fontSize = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Sanoq
        if (phase == Phase.COUNTDOWN) {
            Box(Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                Box(Modifier.size(130.dp).clip(CircleShape).background(Glass))
                Text(game.countdown.coerceAtLeast(1).toString(), color = Gold, fontSize = 72.sp, fontWeight = FontWeight.Black)
            }
        }

        // Pastki tugmalar
        if (phase == Phase.PLAY) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Chip { Text("Ekranga teging — to‘p otiladi", color = Color.White, fontSize = 13.sp) }
                Spacer(Modifier.weight(1f))
                RoundIcon(Icons.Filled.PhotoCamera, "Skrinshot", size = 52) { screenshot() }
            }
        }

        // Pauza oynasi
        if (phase == Phase.PAUSE) {
            Overlay {
                Text("Pauza", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Ink)
                Spacer(Modifier.height(16.dp))
                OverlayButton("Davom etish", Icons.Filled.PlayArrow, Orange) { game.resume() }
                OverlayButton("Qayta boshlash", Icons.Filled.Refresh, Sky) { game.load(game.levelIndex, sizeScale, difficulty) }
                OverlayButton("Menyuga chiqish", Icons.Filled.Home, Color.Gray) { onExit() }
            }
        }

        // Natija oynasi
        if (phase == Phase.WIN || phase == Phase.LOSE) {
            val won = phase == Phase.WIN
            Overlay {
                Text(if (won) "G‘ALABA!" else "Mag‘lubiyat", fontSize = 32.sp, fontWeight = FontWeight.Black, color = if (won) Leaf else Color(0xFFE53935))
                Text(game.resultReason, color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.background(Night, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    StarsRow(game.resultStars, 38)
                }
                Spacer(Modifier.height(10.dp))
                ResultLine("Ball", game.score.toString(), true)
                if (won) ResultLine("Bonus (to‘p va vaqt)", "+" + game.bonus)
                ResultLine("Maxluqlar", (game.monstersTotal - game.monstersLeft).toString() + " / " + game.monstersTotal)
                ResultLine("Qolgan to‘plar", game.shots.toString())
                ResultLine("Yulduzlar", game.starsCollected.toString())
                ResultLine("Rekord", prefs.best(game.levelIndex).toString())
                Spacer(Modifier.height(12.dp))
                if (won && game.levelIndex < LEVELS.size - 1) {
                    OverlayButton("Keyingi daraja", Icons.Filled.SkipNext, Leaf) {
                        game.load(game.levelIndex + 1, sizeScale, difficulty)
                    }
                }
                OverlayButton("Qayta o‘ynash", Icons.Filled.Refresh, Orange) { game.load(game.levelIndex, sizeScale, difficulty) }
                OverlayButton("Natijani skrinshot qilish", Icons.Filled.PhotoCamera, Sky) { screenshot() }
                OverlayButton("Menyuga chiqish", Icons.Filled.Home, Color.Gray) { onExit() }
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, size: Int = 44, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Glass).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = Color.White) }
}

@Composable
private fun Overlay(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(26.dp), color = Color.White, modifier = Modifier.padding(24.dp)) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) { content() }
        }
    }
}

@Composable
private fun OverlayButton(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun ResultLine(label: String, value: String, big: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = Color.Gray, modifier = Modifier.weight(1f), fontSize = 15.sp)
        Text(value, color = if (big) Orange else Ink, fontWeight = FontWeight.Bold, fontSize = if (big) 22.sp else 15.sp)
    }
}

/** Skrinshotga o'yin ma'lumotlari yozilgan banner qo'shadi. */
fun annotate(src: Bitmap, game: Game): Bitmap {
    val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
    val c = Canvas(bmp)
    val w = bmp.width.toFloat()
    val h = bmp.height.toFloat()
    val bh = h * 0.11f
    val bg = Paint().apply { color = android.graphics.Color.argb(200, 16, 20, 28) }
    c.drawRoundRect(RectF(w * 0.03f, h - bh - h * 0.03f, w * 0.97f, h - h * 0.03f), bh * 0.25f, bh * 0.25f, bg)
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(255, 200, 46); textSize = bh * 0.34f; typeface = Typeface.DEFAULT_BOLD
    }
    val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = bh * 0.24f }
    val x = w * 0.07f
    c.drawText("AR Qal’a Hujumi · " + game.level.title, x, h - bh - h * 0.03f + bh * 0.42f, title)
    val stars = if (game.phase == Phase.WIN) " · " + "★".repeat(game.resultStars) else ""
    c.drawText(
        "Ball: " + game.score + " · Maxluqlar: " + (game.monstersTotal - game.monstersLeft) + "/" + game.monstersTotal +
            stars + " · Komilbekov Abdulloh",
        x, h - bh - h * 0.03f + bh * 0.78f, sub,
    )
    return bmp
}
