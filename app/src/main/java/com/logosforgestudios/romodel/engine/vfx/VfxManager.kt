package com.logosforgestudios.romodel.engine.vfx

import com.logosforgestudios.romodel.engine.math.Vec3
import java.util.UUID
import kotlin.math.*
import kotlin.random.Random


enum class VfxEmitterShape { POINT, SPHERE, BOX, CONE, RING }
enum class VfxBlendMode   { ADDITIVE, ALPHA, MULTIPLY }
enum class VfxSimSpace    { LOCAL, WORLD }


data class VfxTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "NewVfx",


    val emitRatePerSec: Float = 20f,
    val burstCount: Int = 0,
    val emitterShape: VfxEmitterShape = VfxEmitterShape.POINT,
    val emitterRadius: Float = 0.5f,
    val emitterHalfExtents: Vec3 = Vec3(0.5f, 0.5f, 0.5f),
    val emitterConeAngleDeg: Float = 30f,


    val lifetimeSecMin: Float = 1.0f,
    val lifetimeSecMax: Float = 2.0f,


    val speedMin: Float = 1.0f,
    val speedMax: Float = 3.0f,


    val gravity: Vec3 = Vec3(0f, -9.81f, 0f),
    val turbulenceStrength: Float = 0f,
    val turbulenceFrequency: Float = 1f,


    val colorStart: FloatArray = floatArrayOf(1f, 0.6f, 0.1f, 1f),
    val colorEnd  : FloatArray = floatArrayOf(1f, 0.1f, 0.0f, 0f),
    val sizeStart : Float = 0.08f,
    val sizeEnd   : Float = 0.0f,
    val rotationSpeedDeg: Float = 0f,


    val blendMode: VfxBlendMode = VfxBlendMode.ADDITIVE,
    val simSpace : VfxSimSpace  = VfxSimSpace.WORLD,
    val maxParticles: Int = 500,
    val textureUri: String? = null
) {
    fun deepCopy() = copy(
        colorStart = colorStart.copyOf(),
        colorEnd   = colorEnd.copyOf()
    )
}


data class Particle(
    var position: Vec3,
    var velocity: Vec3,
    var lifetimeSec: Float,
    var ageSec: Float = 0f,
    var rotationDeg: Float = 0f,

    var r: Float = 1f, var g: Float = 1f, var b: Float = 1f, var a: Float = 1f,
    var size: Float = 0.08f
)


class VfxEmitter(
    val template: VfxTemplate,
    var worldPosition: Vec3 = Vec3.ZERO
) {
    val id: String = UUID.randomUUID().toString()
    var isPlaying: Boolean = false
    var time: Float = 0f

    private val _particles = ArrayList<Particle>(template.maxParticles)
    val particles: List<Particle> get() = _particles

    private var emitAccumulator = 0f
    private val rng = Random(System.nanoTime())

    fun play()  { isPlaying = true; time = 0f; _particles.clear(); spawnBurst() }
    fun stop()  { isPlaying = false }
    fun pause() { isPlaying = false }
    fun resume() {
        isPlaying = true
        if (_particles.isEmpty() && time == 0f) {
            spawnBurst()
        }
    }


    fun update(dtSec: Float) {
        if (!isPlaying) return
        time += dtSec


        emitAccumulator += template.emitRatePerSec * dtSec
        while (emitAccumulator >= 1f && _particles.size < template.maxParticles) {
            _particles.add(spawnParticle())
            emitAccumulator -= 1f
        }


        val iter = _particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.ageSec += dtSec
            if (p.ageSec >= p.lifetimeSec) { iter.remove(); continue }

            val t = (p.ageSec / p.lifetimeSec).coerceIn(0f, 1f)


            p.velocity = p.velocity + template.gravity * dtSec
            if (template.turbulenceStrength > 0f) {
                val freq = template.turbulenceFrequency
                val tx = sin(p.position.y * freq + time * 2.1f) * template.turbulenceStrength
                val ty = sin(p.position.z * freq + time * 1.7f) * template.turbulenceStrength
                val tz = cos(p.position.x * freq + time * 2.4f) * template.turbulenceStrength
                p.velocity = p.velocity + Vec3(tx, ty, tz) * dtSec
            }
            p.position = p.position + p.velocity * dtSec
            p.rotationDeg += template.rotationSpeedDeg * dtSec


            val cs = template.colorStart; val ce = template.colorEnd
            p.r = cs[0] + (ce[0] - cs[0]) * t
            p.g = cs[1] + (ce[1] - cs[1]) * t
            p.b = cs[2] + (ce[2] - cs[2]) * t
            p.a = cs[3] + (ce[3] - cs[3]) * t
            p.size = template.sizeStart + (template.sizeEnd - template.sizeStart) * t
        }
    }


    private fun spawnBurst() {
        repeat(template.burstCount) {
            if (_particles.size < template.maxParticles) _particles.add(spawnParticle())
        }
    }

    private fun spawnParticle(): Particle {
        val pos = sampleEmitterPosition()
        val dir = sampleInitialDirection(pos)
        val speed = rng.nextFloat() * (template.speedMax - template.speedMin) + template.speedMin
        val life  = rng.nextFloat() * (template.lifetimeSecMax - template.lifetimeSecMin) + template.lifetimeSecMin
        val spawnPos = if (template.simSpace == VfxSimSpace.WORLD) worldPosition + pos else pos
        return Particle(
            position = spawnPos,
            velocity = dir * speed,
            lifetimeSec = life,
            rotationDeg = rng.nextFloat() * 360f
        )
    }

    private fun sampleEmitterPosition(): Vec3 = when (template.emitterShape) {
        VfxEmitterShape.POINT -> Vec3.ZERO
        VfxEmitterShape.SPHERE -> {
            val u = rng.nextFloat(); val v = rng.nextFloat()
            val theta = 2f * PI.toFloat() * u
            val phi   = acos(2f * v - 1f)
            val r = template.emitterRadius * cbrt(rng.nextFloat().toDouble()).toFloat()
            Vec3(r * sin(phi) * cos(theta), r * sin(phi) * sin(theta), r * cos(phi))
        }
        VfxEmitterShape.BOX -> {
            val e = template.emitterHalfExtents
            Vec3(
                (rng.nextFloat() * 2f - 1f) * e.x,
                (rng.nextFloat() * 2f - 1f) * e.y,
                (rng.nextFloat() * 2f - 1f) * e.z
            )
        }
        VfxEmitterShape.CONE -> {
            val r = template.emitterRadius * sqrt(rng.nextFloat())
            val theta = 2f * PI.toFloat() * rng.nextFloat()
            Vec3(r * cos(theta), 0f, r * sin(theta))
        }
        VfxEmitterShape.RING -> {
            val theta = 2f * PI.toFloat() * rng.nextFloat()
            Vec3(template.emitterRadius * cos(theta), 0f, template.emitterRadius * sin(theta))
        }
    }

    private fun sampleInitialDirection(localPos: Vec3): Vec3 = when (template.emitterShape) {
        VfxEmitterShape.POINT, VfxEmitterShape.SPHERE, VfxEmitterShape.BOX -> randomUnitVec()
        VfxEmitterShape.CONE -> {
            val halfAngle = template.emitterConeAngleDeg * (PI / 180.0).toFloat()
            val cosAngle = cos(halfAngle)
            val phi = acos(cosAngle + (1f - cosAngle) * rng.nextFloat())
            val theta = 2f * PI.toFloat() * rng.nextFloat()
            Vec3(sin(phi) * cos(theta), cos(phi), sin(phi) * sin(theta))
        }
        VfxEmitterShape.RING -> {
            val n = localPos.normalized()
            (n + Vec3(0f, 1f, 0f)).normalized()
        }
    }

    private fun randomUnitVec(): Vec3 {
        val u = rng.nextFloat(); val v = rng.nextFloat()
        val theta = 2f * PI.toFloat() * u
        val phi = acos(2f * v - 1f)
        return Vec3(sin(phi) * cos(theta), sin(phi) * sin(theta), cos(phi))
    }

    private fun cbrt(x: Double) = if (x >= 0) x.pow(1.0 / 3.0) else -(-x).pow(1.0 / 3.0)
}


class VfxManager {
    private val emitters = LinkedHashMap<String, VfxEmitter>()

    fun createEmitter(template: VfxTemplate, position: Vec3 = Vec3.ZERO): String {
        val e = VfxEmitter(template, position)
        emitters[e.id] = e
        return e.id
    }

    fun removeEmitter(id: String) { emitters.remove(id) }

    fun play(id: String)  = emitters[id]?.play()
    fun stop(id: String)  = emitters[id]?.stop()
    fun pause(id: String) = emitters[id]?.pause()
    fun resume(id: String) = emitters[id]?.resume()

    fun setPosition(id: String, pos: Vec3) { emitters[id]?.worldPosition = pos }


    fun update(dtSec: Float) { for ((_, e) in emitters) e.update(dtSec) }

    fun getParticles(id: String): List<Particle> = emitters[id]?.particles ?: emptyList()
    fun getEmitter(id: String): VfxEmitter? = emitters[id]

    fun allEmitters(): Collection<VfxEmitter> = emitters.values

    fun clear() { emitters.clear() }
}


object VfxPresets {
    fun fire() = VfxTemplate(
        name = "Fire",
        emitRatePerSec = 40f,
        burstCount = 10,
        emitterShape = VfxEmitterShape.CONE,
        emitterRadius = 0.15f,
        emitterConeAngleDeg = 20f,
        lifetimeSecMin = 0.6f, lifetimeSecMax = 1.2f,
        speedMin = 0.8f, speedMax = 2.0f,
        gravity = Vec3(0f, 0.5f, 0f),
        turbulenceStrength = 0.3f, turbulenceFrequency = 2f,
        colorStart = floatArrayOf(1f, 0.85f, 0.1f, 1f),
        colorEnd   = floatArrayOf(0.8f, 0.1f, 0f, 0f),
        sizeStart = 0.12f, sizeEnd = 0.0f,
        rotationSpeedDeg = 60f,
        blendMode = VfxBlendMode.ADDITIVE,
        maxParticles = 300
    )

    fun smoke() = VfxTemplate(
        name = "Smoke",
        emitRatePerSec = 8f,
        emitterShape = VfxEmitterShape.SPHERE,
        emitterRadius = 0.1f,
        lifetimeSecMin = 2.5f, lifetimeSecMax = 4.0f,
        speedMin = 0.2f, speedMax = 0.6f,
        gravity = Vec3(0f, 0.15f, 0f),
        turbulenceStrength = 0.08f, turbulenceFrequency = 0.5f,
        colorStart = floatArrayOf(0.5f, 0.5f, 0.5f, 0.6f),
        colorEnd   = floatArrayOf(0.3f, 0.3f, 0.3f, 0f),
        sizeStart = 0.1f, sizeEnd = 0.5f,
        rotationSpeedDeg = 15f,
        blendMode = VfxBlendMode.ALPHA,
        maxParticles = 150
    )

    fun sparkle() = VfxTemplate(
        name = "Sparkle",
        emitRatePerSec = 60f,
        burstCount = 30,
        emitterShape = VfxEmitterShape.SPHERE,
        emitterRadius = 0.05f,
        lifetimeSecMin = 0.3f, lifetimeSecMax = 0.8f,
        speedMin = 1.5f, speedMax = 4.0f,
        gravity = Vec3(0f, -6f, 0f),
        turbulenceStrength = 0f,
        colorStart = floatArrayOf(1f, 1f, 0.6f, 1f),
        colorEnd   = floatArrayOf(1f, 0.4f, 0f, 0f),
        sizeStart = 0.04f, sizeEnd = 0.0f,
        rotationSpeedDeg = 0f,
        blendMode = VfxBlendMode.ADDITIVE,
        maxParticles = 200
    )

    fun explosion() = VfxTemplate(
        name = "Explosion",
        emitRatePerSec = 0f,
        burstCount = 150,
        emitterShape = VfxEmitterShape.SPHERE,
        emitterRadius = 0.2f,
        lifetimeSecMin = 0.5f, lifetimeSecMax = 1.5f,
        speedMin = 3f, speedMax = 8f,
        gravity = Vec3(0f, -4f, 0f),
        turbulenceStrength = 0.5f, turbulenceFrequency = 3f,
        colorStart = floatArrayOf(1f, 0.7f, 0.1f, 1f),
        colorEnd   = floatArrayOf(0.2f, 0.1f, 0.1f, 0f),
        sizeStart = 0.15f, sizeEnd = 0.0f,
        rotationSpeedDeg = 180f,
        blendMode = VfxBlendMode.ADDITIVE,
        maxParticles = 300
    )

    fun rain() = VfxTemplate(
        name = "Rain",
        emitRatePerSec = 120f,
        emitterShape = VfxEmitterShape.BOX,
        emitterHalfExtents = Vec3(5f, 0f, 5f),
        lifetimeSecMin = 1.0f, lifetimeSecMax = 1.8f,
        speedMin = 0.1f, speedMax = 0.3f,
        gravity = Vec3(0f, -12f, 0f),
        turbulenceStrength = 0.05f, turbulenceFrequency = 0.8f,
        colorStart = floatArrayOf(0.6f, 0.8f, 1f, 0.8f),
        colorEnd   = floatArrayOf(0.4f, 0.6f, 1f, 0f),
        sizeStart = 0.02f, sizeEnd = 0.01f,
        blendMode = VfxBlendMode.ALPHA,
        maxParticles = 600
    )
}
