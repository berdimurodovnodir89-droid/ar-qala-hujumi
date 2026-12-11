// AR Qal'a Hujumi — o'yin mantiqi: darajalar, fizika, to'qnashuvlar, ball hisobi
package uz.komilbekov.argame

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ============================ VEKTOR ============================
data class V3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V3(x * s, y * s, z * s)
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun len() = sqrt(x * x + y * y + z * z)
    fun norm(): V3 { val l = len(); return if (l < 1e-6f) V3(0f, 1f, 0f) else this * (1f / l) }
    fun xzLen() = sqrt(x * x + z * z)

    companion object {
        val ZERO = V3(0f, 0f, 0f)
        val ONE = V3(1f, 1f, 1f)
    }
}

// ============================ OBYEKTLAR ============================
enum class Kind(val model: String, val title: String) {
    CRATE("models/crate.glb", "Yog‘och quti"),
    STONE("models/stone.glb", "Tosh devor"),
    MONSTER("models/monster.glb", "Yashil maxluq"),
    BOSS("models/boss.glb", "Boss maxluq"),
    TNT("models/tnt.glb", "TNT bochka"),
    STAR("models/star.glb", "Oltin yulduz"),
}

/** Daraja tavsifidagi element (S=1 o'lchamida, metr). y — pastki tomoni. */
data class Item(
    val kind: Kind,
    val x: Float, val y: Float, val z: Float,
    val sx: Float = 0.14f, val sy: Float = 0.14f, val sz: Float = 0.14f,
    val moveAmp: Float = 0f, val moveSpeed: Float = 0f, val phase: Float = 0f,
)

data class LevelDef(val title: String, val subtitle: String, val shots: Int, val time: Int, val items: List<Item>)

private const val YT = 0.04f   // platforma yuzasi balandligi
private const val PLATFORM_R = 0.6f

private fun crate(x: Float, y: Float, z: Float) = Item(Kind.CRATE, x, y, z)
private fun monster(x: Float, y: Float, z: Float, amp: Float = 0f, speed: Float = 0f, phase: Float = 0f) =
    Item(Kind.MONSTER, x, y, z, 0.14f, 0.15f, 0.14f, amp, speed, phase)
private fun boss(x: Float, y: Float, z: Float) = Item(Kind.BOSS, x, y, z, 0.18f, 0.2f, 0.18f)
private fun tnt(x: Float, y: Float, z: Float) = Item(Kind.TNT, x, y, z, 0.12f, 0.14f, 0.12f)
private fun stone(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) = Item(Kind.STONE, x, y, z, sx, sy, sz)
private fun star(x: Float, y: Float, z: Float) = Item(Kind.STAR, x, y, z, 0.1f, 0.1f, 0.04f)

val LEVELS = listOf(
    LevelDef(
        "1. Yashil bog‘", "3 ta maxluq · qutilar", 8, 60,
        listOf(
            crate(-0.2f, YT, -0.1f), monster(-0.2f, YT + 0.14f, -0.1f),
            monster(0f, YT, -0.22f),
            crate(0.22f, YT, 0f), crate(0.22f, YT + 0.14f, 0f), monster(0.22f, YT + 0.28f, 0f),
            star(0f, 0.32f, 0.05f),
        ),
    ),
    LevelDef(
        "2. Tosh qal’a", "4 ta maxluq · tosh devor · TNT", 8, 75,
        listOf(
            stone(0f, YT, 0.16f, 0.46f, 0.12f, 0.07f),
            monster(-0.13f, YT, -0.04f), tnt(0f, YT, -0.04f), monster(0.13f, YT, -0.04f),
            stone(-0.36f, YT, -0.12f, 0.1f, 0.24f, 0.1f), crate(-0.36f, YT + 0.24f, -0.12f),
            monster(-0.36f, YT + 0.38f, -0.12f),
            crate(0.36f, YT, -0.2f), crate(0.36f, YT + 0.14f, -0.2f), crate(0.36f, YT + 0.28f, -0.2f),
            monster(0.36f, YT + 0.42f, -0.2f),
            star(0f, 0.36f, -0.04f),
        ),
    ),
    LevelDef(
        "3. Boss qal’asi", "Boss · harakatlanuvchi maxluqlar", 10, 90,
        listOf(
            boss(0f, YT, -0.32f), tnt(0.17f, YT, -0.32f),
            stone(0f, YT, -0.12f, 0.5f, 0.16f, 0.07f),
            monster(-0.25f, YT, 0.12f, 0.13f, 1.3f, 0f),
            monster(0.22f, YT, 0.26f, 0.12f, 1.8f, 1.5f),
            crate(-0.38f, YT, -0.25f), crate(-0.38f, YT + 0.14f, -0.25f), monster(-0.38f, YT + 0.28f, -0.25f),
            star(-0.3f, 0.34f, 0.2f), star(0.3f, 0.4f, -0.2f),
        ),
    ),
)

class Obj(
    val id: Int,
    val kind: Kind,
    start: V3,
    val size: V3,
    val modelScale: V3,
    val moveAmp: Float,
    val moveSpeed: Float,
    val phase: Float,
) {
    var pos by mutableStateOf(start)          // pastki markaz (yulduzda — markaz)
    var rot by mutableStateOf(V3.ZERO)        // gradus
    var vis by mutableStateOf(V3.ONE)         // vizual masshtab ko'paytuvchisi
    var bob by mutableFloatStateOf(0f)        // tebranish (faqat ko'rinish)
    var shown by mutableStateOf(true)

    var basePos = start
    var supportId: Int? = null
    var hp = if (kind == Kind.BOSS) 2 else 1
    var dynamic = false
    var knocked = false
    var vel = V3.ZERO
    var angVel = V3.ZERO
    var dying = -1f
    var hurt = -1f
    var fallStartY = 0f
    var lastBallHit = -10f

    val active get() = shown && dying < 0f
    val isMonster get() = kind == Kind.MONSTER || kind == Kind.BOSS
    fun center() = if (kind == Kind.STAR) pos else V3(pos.x, pos.y + size.y / 2f, pos.z)
    fun half() = size * 0.5f
}

class Boom(val id: Int, val pos: V3, val maxScale: Float) {
    var t = 0f
    var scale by mutableFloatStateOf(0.01f)
    var shown by mutableStateOf(true)
}

enum class Phase { SCAN, PLACE, COUNTDOWN, PLAY, PAUSE, WIN, LOSE }

/** Qiyinlik: 0 — oson, 1 — o'rta, 2 — qiyin. */
class Game(
    private val sfx: (String) -> Unit,
    private val vibrate: (Long) -> Unit,
    private val onFinished: (level: Int, score: Int, stars: Int, won: Boolean) -> Unit,
) {
    val objs = mutableStateListOf<Obj>()
    val booms = mutableStateListOf<Boom>()

    var S by mutableFloatStateOf(1f)
    var levelIndex by mutableIntStateOf(0)
    var levelSerial by mutableIntStateOf(0)
    var phase by mutableStateOf(Phase.SCAN)
    var score by mutableIntStateOf(0)
    var shots by mutableIntStateOf(0)
    var maxShots by mutableIntStateOf(0)
    var timeLeft by mutableFloatStateOf(0f)
    var monstersLeft by mutableIntStateOf(0)
    var monstersTotal by mutableIntStateOf(0)
    var starsCollected by mutableIntStateOf(0)
    var countdown by mutableIntStateOf(3)
    var message by mutableStateOf<String?>(null)
    var resultStars by mutableIntStateOf(0)
    var bonus by mutableIntStateOf(0)
    var resultReason by mutableStateOf("")

    var ballPos by mutableStateOf<V3?>(null)
    var ballRot by mutableStateOf(V3.ZERO)
    private var ballVel = V3.ZERO
    private var ballLife = 0f
    private var ballBounces = 0

    private var difficulty = 1
    private var t = 0f
    private var msgTime = 0f
    private var countdownTimer = 0f
    private var endTimer = 0f
    private var idleTimer = 0f
    private var nextId = 1
    private val pendingTnt = mutableListOf<Pair<Obj, Float>>()
    private val rnd = Random(42)

    val level get() = LEVELS[levelIndex]
    private val ballR get() = 0.035f * S

    fun groundY(p: V3) = if (p.xzLen() < PLATFORM_R * S) YT * S else 0f

    /** Darajani yuklash (maydon allaqachon joylashtirilgan bo'lsa — darhol sanoq). */
    fun load(index: Int, sizeScale: Float, diff: Int) {
        levelIndex = index; S = sizeScale; difficulty = diff
        val def = LEVELS[index]
        objs.clear(); booms.clear(); pendingTnt.clear()
        ballPos = null
        levelSerial++
        val made = mutableListOf<Obj>()
        for (it in def.items) {
            val base = when (it.kind) {
                Kind.STONE -> V3(it.sx / 0.14f, it.sy / 0.14f, it.sz / 0.14f)
                else -> V3.ONE
            } * S
            val speedMul = when (diff) { 0 -> 0.8f; 2 -> 1.3f; else -> 1f }
            made += Obj(
                nextId++, it.kind, V3(it.x, it.y, it.z) * S, V3(it.sx, it.sy, it.sz) * S, base,
                it.moveAmp * S, it.moveSpeed * speedMul, it.phase,
            )
        }
        // Kim kimning ustida turganini aniqlash
        for (o in made) {
            if (o.kind == Kind.STAR) continue
            o.supportId = made.firstOrNull { b ->
                b !== o && b.kind != Kind.STAR &&
                    abs(b.pos.y + b.size.y - o.pos.y) < 0.006f * S &&
                    abs(b.pos.x - o.pos.x) < (b.size.x + o.size.x) / 2f &&
                    abs(b.pos.z - o.pos.z) < (b.size.z + o.size.z) / 2f
            }?.id
        }
        objs.addAll(made)
        score = 0; starsCollected = 0; bonus = 0; resultStars = 0
        maxShots = (def.shots + when (diff) { 0 -> 3; 2 -> -2; else -> 0 }).coerceAtLeast(3)
        shots = maxShots
        timeLeft = def.time * when (diff) { 0 -> 1.5f; 2 -> 0.75f; else -> 1f }
        monstersTotal = made.count { it.isMonster }
        monstersLeft = monstersTotal
        endTimer = 0f; idleTimer = 0f; message = null
        if (phase != Phase.SCAN && phase != Phase.PLACE) startCountdown()
    }

    fun startCountdown() {
        phase = Phase.COUNTDOWN; countdown = 3; countdownTimer = 0f; sfx("tick")
    }

    fun pause() { if (phase == Phase.PLAY) phase = Phase.PAUSE }
    fun resume() { if (phase == Phase.PAUSE) phase = Phase.PLAY }

    private fun say(text: String) { message = text; msgTime = 1.6f }

    /** O'yinchi ekranga tekkanda: to'p kameradan nishon tomon otiladi (lokal koordinatada). */
    fun throwBall(origin: V3, dir: V3): Boolean {
        if (phase != Phase.PLAY || ballPos != null || shots <= 0) return false
        shots--
        val d = dir.norm()
        ballPos = origin + d * 0.12f + V3(0f, -0.04f, 0f)
        ballVel = d * 4.2f + V3(0f, 0.8f, 0f)
        ballLife = 0f; ballBounces = 0
        sfx("throw")
        return true
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        if (phase == Phase.PAUSE) return
        t += dt
        if (msgTime > 0f) { msgTime -= dt; if (msgTime <= 0f) message = null }

        if (phase == Phase.COUNTDOWN) {
            countdownTimer += dt
            if (countdownTimer >= 0.8f) {
                countdownTimer = 0f; countdown--
                if (countdown <= 0) { phase = Phase.PLAY; sfx("go"); say("Boshladik! Ekranga tegib oting") } else sfx("tick")
            }
        }
        animate(dt)
        if (phase == Phase.PLAY || phase == Phase.WIN || phase == Phase.LOSE) {
            val steps = 4
            repeat(steps) { stepBall(dt / steps) }
            repeat(2) { stepObjects(dt / 2) }
            stepPendingTnt(dt)
        }
        if (phase == Phase.PLAY) {
            timeLeft = max(0f, timeLeft - dt)
            checkEnd(dt)
        }
    }

    // ------------------------------------------------------------ animatsiya
    private fun animate(dt: Float) {
        for (o in objs) {
            if (!o.shown) continue
            if (o.dying >= 0f) {
                o.dying += dt
                val k = (o.dying / 0.4f).coerceAtMost(1f)
                val s = if (k < 0.35f) 1f + k * 1.4f else max(0.001f, (1f - k) / 0.65f * 1.49f)
                o.vis = V3(s, s, s)
                o.pos = o.pos + V3(0f, 0.35f * S * dt, 0f)
                o.rot = o.rot + V3(0f, 540f * dt, 0f)
                if (k >= 1f) o.shown = false
                continue
            }
            when (o.kind) {
                Kind.MONSTER, Kind.BOSS -> {
                    if (!o.dynamic) {
                        o.bob = 0.006f * S * sin(3.2f * t + o.phase + o.id)
                        if (o.moveAmp > 0f && phase == Phase.PLAY) {
                            o.basePos = o.basePos
                            val x = o.basePos.x + o.moveAmp * sin(o.moveSpeed * t + o.phase)
                            o.pos = V3(x, o.pos.y, o.pos.z)
                        }
                    } else o.bob = 0f
                    val sq = 0.04f * sin(6f * t + o.id)
                    var s = 1f
                    if (o.hurt >= 0f) {
                        o.hurt += dt
                        s = 1f + 0.25f * sin(o.hurt * 30f) * (1f - o.hurt / 0.5f)
                        if (o.hurt > 0.5f) o.hurt = -1f
                    }
                    o.vis = V3(s * (1f + sq), s * (1f - sq), s * (1f + sq))
                }
                Kind.STAR -> {
                    o.rot = V3(0f, (o.rot.y + 120f * dt) % 360f, 0f)
                    o.bob = 0.015f * S * sin(2f * t + o.id)
                }
                else -> {}
            }
        }
        for (b in booms) {
            if (!b.shown) continue
            b.t += dt
            val k = b.t / 0.45f
            b.scale = max(0.001f, if (k < 0.6f) b.maxScale * (k / 0.6f) else b.maxScale * (1f - (k - 0.6f) / 0.4f))
            if (k >= 1f) b.shown = false
        }
        ballPos?.let { ballRot = ballRot + V3(720f * dt, 0f, 0f) }
    }

    // ------------------------------------------------------------ to'p
    private fun stepBall(dt: Float) {
        var p = ballPos ?: return
        ballLife += dt
        ballVel = ballVel + V3(0f, -4f * dt, 0f)
        p = p + ballVel * dt
        val r = ballR
        // yer / platforma
        val gy = groundY(p)
        if (p.y - r < gy && ballVel.y < 0f) {
            p = V3(p.x, gy + r, p.z)
            ballVel = V3(ballVel.x * 0.75f, -ballVel.y * 0.45f, ballVel.z * 0.75f)
            ballBounces++
        }
        for (o in objs) {
            if (!o.active) continue
            if (t - o.lastBallHit < 0.12f) continue
            when (o.kind) {
                Kind.MONSTER, Kind.BOSS -> {
                    val c = o.center() + V3(0f, o.bob, 0f)
                    val d = p - c
                    val rr = o.size.x / 2f + r
                    if (d.len() < rr) {
                        o.lastBallHit = t
                        val n = d.norm()
                        p = c + n * rr
                        ballVel = reflect(ballVel, n) * 0.4f
                        hitMonster(o, ballVel + n * -1f)
                    }
                }
                Kind.STAR -> {
                    if ((p - (o.pos + V3(0f, o.bob, 0f))).len() < 0.06f * S + r) collectStar(o)
                }
                else -> {
                    val hit = sphereBox(p, r, o.center(), o.half()) ?: continue
                    o.lastBallHit = t
                    val (n, closest) = hit
                    p = closest + n * (r + 0.001f)
                    when (o.kind) {
                        Kind.CRATE -> {
                            knock(o, ballVel * 0.55f + V3(0f, 0.6f * S, 0f))
                            ballVel = reflect(ballVel, n) * 0.35f
                            sfx("wood"); vibrate(20)
                        }
                        Kind.TNT -> {
                            ballVel = reflect(ballVel, n) * 0.3f
                            explode(o)
                        }
                        else -> {
                            ballVel = reflect(ballVel, n) * 0.45f
                            sfx("stone")
                        }
                    }
                }
            }
        }
        ballPos = p
        val dead = ballLife > 3.2f || p.y < -1.5f || p.len() > 6f || ballBounces >= 3 ||
            (ballBounces > 0 && ballVel.len() < 0.25f)
        if (dead) ballPos = null
    }

    private fun reflect(v: V3, n: V3): V3 {
        val d = v.dot(n)
        return if (d < 0f) v - n * (2f * d) else v
    }

    /** Shar va AABB to'qnashuvi: (normal, eng yaqin nuqta) yoki null. */
    private fun sphereBox(p: V3, r: Float, c: V3, h: V3): Pair<V3, V3>? {
        val cx = p.x.coerceIn(c.x - h.x, c.x + h.x)
        val cy = p.y.coerceIn(c.y - h.y, c.y + h.y)
        val cz = p.z.coerceIn(c.z - h.z, c.z + h.z)
        val closest = V3(cx, cy, cz)
        val d = p - closest
        val l = d.len()
        if (l > r) return null
        val n = if (l > 1e-5f) d * (1f / l) else {
            // markaz quti ichida — eng kichik chuqurlik o'qi bo'yicha
            val dx = h.x - abs(p.x - c.x); val dy = h.y - abs(p.y - c.y); val dz = h.z - abs(p.z - c.z)
            when {
                dx <= dy && dx <= dz -> V3(if (p.x > c.x) 1f else -1f, 0f, 0f)
                dy <= dz -> V3(0f, if (p.y > c.y) 1f else -1f, 0f)
                else -> V3(0f, 0f, if (p.z > c.z) 1f else -1f)
            }
        }
        return n to closest
    }

    // ------------------------------------------------------------ hodisalar
    private fun hitMonster(o: Obj, push: V3) {
        if (!o.active) return
        if (o.kind == Kind.BOSS && o.hp > 1) {
            o.hp--
            o.hurt = 0f
            score += 50
            val dir = V3(push.x, 0f, push.z).norm() * (0.04f * S)
            o.pos = o.pos + dir; o.basePos = o.basePos + dir
            sfx("hurt"); vibrate(60)
            say("Boss jarohatlandi! Yana 1 zarba")
            return
        }
        kill(o, if (o.kind == Kind.BOSS) "BOSS yengildi! +300" else "Maxluq yo‘q qilindi! +100")
    }

    private fun kill(o: Obj, text: String) {
        if (!o.active) return
        o.dying = 0f
        o.dynamic = false
        score += if (o.kind == Kind.BOSS) 300 else 100
        sfx("pop"); vibrate(40)
        say(text)
        release(o)
    }

    private fun collectStar(o: Obj) {
        if (!o.active) return
        o.dying = 0f
        starsCollected++
        score += 50
        timeLeft += 5f
        sfx("star")
        say("Yulduz! +50 ball, +5 soniya")
    }

    private fun knock(o: Obj, v: V3) {
        if (!o.active) return
        if (!o.knocked) { o.knocked = true; score += 10 }
        if (!o.dynamic) { o.dynamic = true; o.fallStartY = o.pos.y; release(o) }
        o.vel = o.vel * 0.3f + v
        o.angVel = V3(rnd.nextFloat() * 400f - 200f, rnd.nextFloat() * 200f - 100f, rnd.nextFloat() * 400f - 200f)
    }

    /** Ustida turgan obyektlar tayanchsiz qoladi va qulaydi. */
    private fun release(base: Obj) {
        for (o in objs) {
            if (o.supportId == base.id && o.active && !o.dynamic) {
                o.supportId = null
                o.dynamic = true
                o.fallStartY = o.pos.y
                o.vel = V3((rnd.nextFloat() - 0.5f) * 0.3f * S, 0f, (rnd.nextFloat() - 0.5f) * 0.3f * S) + base.vel * 0.3f
                o.angVel = V3(rnd.nextFloat() * 120f - 60f, 0f, rnd.nextFloat() * 120f - 60f)
                release(o)
            }
        }
    }

    private fun explode(o: Obj) {
        if (!o.shown || o.dying >= 0f) return
        o.shown = false
        o.dying = 1f
        val c = o.center()
        booms += Boom(nextId++, c, 0.75f * S)
        score += 30
        sfx("boom"); vibrate(150)
        say("PORTLASH! 💥")
        release(o)
        val radius = 0.3f * S
        for (x in objs.toList()) {
            if (!x.active || x === o) continue
            val d = x.center() - c
            val dist = d.len()
            if (dist > radius * 1.3f) continue
            when (x.kind) {
                Kind.MONSTER -> if (dist < radius) kill(x, "Portlash maxluqni yo‘q qildi! +100")
                Kind.BOSS -> if (dist < radius) hitMonster(x, d)
                Kind.TNT -> if (pendingTnt.none { it.first === x }) pendingTnt += x to 0.18f
                Kind.STAR -> if (dist < radius) collectStar(x)
                Kind.CRATE -> knock(x, d.norm() * (1.8f * S) + V3(0f, 1.2f * S, 0f))
                Kind.STONE -> if (dist < radius) knock(x, d.norm() * (0.9f * S) + V3(0f, 0.7f * S, 0f))
            }
        }
    }

    private fun stepPendingTnt(dt: Float) {
        if (pendingTnt.isEmpty()) return
        val ready = mutableListOf<Obj>()
        val it = pendingTnt.listIterator()
        while (it.hasNext()) {
            val (o, left) = it.next()
            val l = left - dt
            if (l <= 0f) { ready += o; it.remove() } else it.set(o to l)
        }
        ready.forEach { explode(it) }
    }

    // ------------------------------------------------------------ fizika
    private fun stepObjects(dt: Float) {
        val g = 4f * S
        for (o in objs) {
            if (!o.active || !o.dynamic) continue
            val prevBottom = o.pos.y
            o.vel = o.vel + V3(0f, -g * dt, 0f)
            var p = o.pos + o.vel * dt
            o.rot = o.rot + o.angVel * dt
            var landed = false
            var impact = 0f

            // boshqa obyektlar bilan
            for (x in objs) {
                if (x === o || !x.active || x.kind == Kind.STAR) continue
                val oc = V3(p.x, p.y + o.size.y / 2f, p.z)
                val xc = x.center()
                val ox = (o.size.x + x.size.x) / 2f - abs(oc.x - xc.x)
                val oy = (o.size.y + x.size.y) / 2f - abs(oc.y - xc.y)
                val oz = (o.size.z + x.size.z) / 2f - abs(oc.z - xc.z)
                if (ox <= 0f || oy <= 0f || oz <= 0f) continue
                val speed = o.vel.len()
                val xTop = x.pos.y + x.size.y
                if (prevBottom >= xTop - 0.02f * S && o.vel.y <= 0f) {
                    // ustiga qo'nish
                    impact = max(impact, -o.vel.y)
                    p = V3(p.x, xTop, p.z)
                    o.vel = V3(o.vel.x * 0.6f, 0f, o.vel.z * 0.6f)
                    landed = true
                    if (x.isMonster && speed > 0.35f * S) kill(x, "Ezib tashlandi! +100")
                    continue
                }
                // yon tomondan urilish
                when {
                    x.isMonster && speed > 0.45f * S -> hitMonster(x, o.vel)
                    x.kind == Kind.TNT && speed > 0.7f * S -> pendingTnt += x to 0.05f
                    x.kind == Kind.CRATE && speed > 0.3f * S -> knock(x, o.vel * 0.6f)
                }
                if (ox < oz) {
                    val s = if (oc.x > xc.x) 1f else -1f
                    p = V3(p.x + s * ox, p.y, p.z); o.vel = V3(-o.vel.x * 0.3f, o.vel.y, o.vel.z)
                } else {
                    val s = if (oc.z > xc.z) 1f else -1f
                    p = V3(p.x, p.y, p.z + s * oz); o.vel = V3(o.vel.x, o.vel.y, -o.vel.z * 0.3f)
                }
            }

            val gy = groundY(p)
            if (p.y < gy) {
                impact = max(impact, -o.vel.y)
                p = V3(p.x, gy, p.z)
                o.vel = if (o.vel.y < -0.4f * S) V3(o.vel.x * 0.7f, -o.vel.y * 0.25f, o.vel.z * 0.7f)
                else V3(o.vel.x, 0f, o.vel.z)
                landed = true
            }
            if (landed) {
                val f = max(0f, 1f - 6f * dt)
                o.vel = V3(o.vel.x * f, o.vel.y, o.vel.z * f)
                o.angVel = o.angVel * 0.85f
                if (o.isMonster) {
                    val fell = o.fallStartY - p.y
                    if (fell > 0.07f * S || impact > 0.9f * S) {
                        o.pos = p
                        kill(o, "Yiqilib tushdi! +100")
                        continue
                    }
                }
                if (o.vel.len() < 0.04f * S && abs(o.vel.y) < 0.01f) {
                    o.dynamic = false
                    o.vel = V3.ZERO; o.angVel = V3.ZERO
                    o.basePos = p
                    o.fallStartY = p.y
                }
            }
            if (p.y < -2f) { o.shown = false; if (o.isMonster) kill(o, "Yiqilib tushdi! +100") }
            o.pos = p
        }
    }

    // ------------------------------------------------------------ yakun
    private fun checkEnd(dt: Float) {
        monstersLeft = objs.count { it.isMonster && it.active }
        if (monstersLeft == 0) {
            endTimer += dt
            if (endTimer > 1.0f) finish(true, "Barcha maxluqlar yengildi!")
            return
        }
        if (timeLeft <= 0f) { finish(false, "Vaqt tugadi"); return }
        val busy = ballPos != null || objs.any { it.active && it.dynamic } || pendingTnt.isNotEmpty()
        if (shots <= 0 && !busy) {
            idleTimer += dt
            if (idleTimer > 1.5f) finish(false, "Urinishlar (to‘plar) tugadi")
        } else idleTimer = 0f
    }

    private fun finish(won: Boolean, reason: String) {
        resultReason = reason
        if (won) {
            bonus = shots * 50 + timeLeft.toInt() * 5
            score += bonus
            resultStars = when {
                shots >= (maxShots + 1) / 2 -> 3
                shots >= 1 -> 2
                else -> 1
            }
            phase = Phase.WIN
            sfx("win"); vibrate(200)
        } else {
            bonus = 0; resultStars = 0
            phase = Phase.LOSE
            sfx("lose"); vibrate(300)
        }
        onFinished(levelIndex, score, resultStars, won)
    }
}

/** Kichik yordamchi: 0..1 oralig'ida silliq o'tish. */
fun smooth(k: Float) = (min(1f, max(0f, k))).let { it * it * (3 - 2 * it) }

