package com.emofloat.companion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class Bmo3DRenderer(
    private val getMotion: () -> EmoBodyMotion,
    private val getTheme: () -> VisorTheme,
    private val getMusicActive: () -> Boolean,
    private val getCharging: () -> Boolean,
    private val getBattery: () -> Int,
    private val getSpeaking: () -> Boolean
) : GLSurfaceView.Renderer {

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var programId = 0
    private var posAttr = -1
    private var texAttr = -1
    private var mvpUniform = -1
    private var texUniform = -1

    private var unitCubeBuffer: FloatBuffer? = null
    private var unitTexBuffer: FloatBuffer? = null

    private var frontTextureId = 0
    private var sideTextureId = 0
    private var bodyTextureId = 0
    private var limbTextureId = 0

    private var lastFrameMs = 0L
    private var animTime = 0f
    private var lastTheme: VisorTheme? = null
    private var lastMusic = false
    private var lastCharging = false
    private var lastBattery = -1
    private var lastSpeaking = false

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform sampler2D uTexture;
        varying vec2 vTexCoord;
        void main() {
            gl_FragColor = texture2D(uTexture, vTexCoord);
        }
    """.trimIndent()

    init {
        val cubeVerts = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,   0.5f, -0.5f,  0.5f,   0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f,  0.5f,   0.5f,  0.5f,  0.5f,  -0.5f,  0.5f,  0.5f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  -0.5f, -0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,   0.5f,  0.5f, -0.5f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f,  -0.5f, -0.5f,  0.5f,  -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,  -0.5f,  0.5f,  0.5f,  -0.5f,  0.5f, -0.5f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,   0.5f, -0.5f, -0.5f,   0.5f,  0.5f, -0.5f,
             0.5f, -0.5f,  0.5f,   0.5f,  0.5f, -0.5f,   0.5f,  0.5f,  0.5f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,   0.5f,  0.5f,  0.5f,   0.5f,  0.5f, -0.5f,
            -0.5f,  0.5f,  0.5f,   0.5f,  0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,   0.5f, -0.5f, -0.5f,   0.5f, -0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,   0.5f, -0.5f,  0.5f,  -0.5f, -0.5f,  0.5f
        )

        val faceTex = floatArrayOf(
            0f, 1f,  1f, 1f,  1f, 0f,
            0f, 1f,  1f, 0f,  0f, 0f
        )
        val allTex = FloatArray(36 * 2)
        for (face in 0 until 6) {
            faceTex.copyInto(allTex, destinationOffset = face * 12)
        }

        unitCubeBuffer = ByteBuffer.allocateDirect(cubeVerts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(cubeVerts)
                position(0)
            }

        unitTexBuffer = ByteBuffer.allocateDirect(allTex.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(allTex)
                position(0)
            }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.05f, 0.09f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vShader)
            GLES20.glAttachShader(prog, fShader)
            GLES20.glLinkProgram(prog)
        }

        posAttr = GLES20.glGetAttribLocation(programId, "aPosition")
        texAttr = GLES20.glGetAttribLocation(programId, "aTexCoord")
        mvpUniform = GLES20.glGetUniformLocation(programId, "uMVPMatrix")
        texUniform = GLES20.glGetUniformLocation(programId, "uTexture")

        rebuildTexturesIfNeeded(force = true)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.frustumM(projMatrix, 0, -ratio, ratio, -1f, 1f, 2f, 12f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.25f, 4.4f, 0f, -0.1f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = android.os.SystemClock.uptimeMillis()
        if (lastFrameMs != 0L) {
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
            animTime += dt
        }
        lastFrameMs = now

        val theme = getTheme()
        val music = getMusicActive()
        val charging = getCharging()
        val battery = getBattery()
        val speaking = getSpeaking()
        if (theme != lastTheme || music != lastMusic || charging != lastCharging || battery != lastBattery || speaking != lastSpeaking) {
            rebuildTexturesIfNeeded(force = false)
            lastTheme = theme
            lastMusic = music
            lastCharging = charging
            lastBattery = battery
            lastSpeaking = speaking
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(programId)

        val effectiveMotion = if (music && getMotion() == EmoBodyMotion.IDLE) EmoBodyMotion.DANCE else getMotion()

        var bodyYaw = sin(animTime * 1.1f) * 14f
        var bodyPitch = 0f
        var jumpOffsetY = 0f
        var leftArmAngle = 0f
        var rightArmAngle = 0f
        var leftArmSwingZ = 0f
        var rightArmSwingZ = 0f
        var leftLegAngle = 0f
        var rightLegAngle = 0f

        when (effectiveMotion) {
            EmoBodyMotion.IDLE -> {
                jumpOffsetY = sin(animTime * 2.4f) * 0.03f
                leftArmAngle = sin(animTime * 2.4f) * 8f
                rightArmAngle = -sin(animTime * 2.4f) * 8f
            }
            EmoBodyMotion.TURN -> {
                bodyYaw = (animTime * 160f) % 360f
            }
            EmoBodyMotion.RUN -> {
                val stride = sin(animTime * 13f)
                bodyPitch = 10f
                jumpOffsetY = abs(cos(animTime * 13f)) * 0.14f
                leftLegAngle = stride * 42f
                rightLegAngle = -stride * 42f
                rightArmAngle = stride * 48f
                leftArmAngle = -stride * 48f
            }
            EmoBodyMotion.CLAP -> {
                val clapPhase = abs(sin(animTime * 8f))
                jumpOffsetY = clapPhase * 0.05f
                leftArmSwingZ = -clapPhase * 42f
                rightArmSwingZ = clapPhase * 42f
                leftArmAngle = -35f
                rightArmAngle = -35f
            }
            EmoBodyMotion.JUMP -> {
                val hop = abs(sin(animTime * 5.2f))
                jumpOffsetY = hop * 0.55f
                leftArmAngle = -hop * 55f
                rightArmAngle = -hop * 55f
                leftLegAngle = hop * 28f
                rightLegAngle = -hop * 20f
            }
            EmoBodyMotion.DANCE -> {
                val beat = sin(animTime * 8.5f)
                val groove = cos(animTime * 4.25f)
                bodyYaw = groove * 24f
                jumpOffsetY = abs(beat) * 0.18f
                leftArmAngle = -45f + beat * 35f
                rightArmAngle = -45f - beat * 35f
                leftLegAngle = beat * 26f
                rightLegAngle = -beat * 26f
            }
        }

        // 1. Main 3D BMO Chassis
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, jumpOffsetY, 0f)
        Matrix.rotateM(modelMatrix, 0, bodyYaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
        val chassisMatrix = modelMatrix.copyOf()
        Matrix.scaleM(modelMatrix, 0, 1.05f, 1.25f, 0.85f)
        drawUnitCube(frontTextureId)

        // 2. Left Arm (pivoted from chassis shoulder)
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = -0.64f,
            pivotY = 0.08f,
            pivotZ = 0f,
            rotX = leftArmAngle,
            rotZ = leftArmSwingZ,
            length = 0.58f,
            thickness = 0.14f,
            isLeg = false
        )

        // 3. Right Arm
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = 0.64f,
            pivotY = 0.08f,
            pivotZ = 0f,
            rotX = rightArmAngle,
            rotZ = rightArmSwingZ,
            length = 0.58f,
            thickness = 0.14f,
            isLeg = false
        )

        // 4. Left Leg
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = -0.26f,
            pivotY = -0.64f,
            pivotZ = 0.05f,
            rotX = leftLegAngle,
            rotZ = 0f,
            length = 0.44f,
            thickness = 0.16f,
            isLeg = true
        )

        // 5. Right Leg
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = 0.26f,
            pivotY = -0.64f,
            pivotZ = 0.05f,
            rotX = rightLegAngle,
            rotZ = 0f,
            length = 0.44f,
            thickness = 0.16f,
            isLeg = true
        )
    }

    private fun drawLimb(
        parentMatrix: FloatArray,
        pivotX: Float,
        pivotY: Float,
        pivotZ: Float,
        rotX: Float,
        rotZ: Float,
        length: Float,
        thickness: Float,
        isLeg: Boolean
    ) {
        val m = parentMatrix.copyOf()
        Matrix.translateM(m, 0, pivotX, pivotY, pivotZ)
        Matrix.rotateM(m, 0, rotX, 1f, 0f, 0f)
        Matrix.rotateM(m, 0, rotZ, 0f, 0f, 1f)
        Matrix.translateM(m, 0, 0f, -length * 0.5f, 0f)
        Matrix.scaleM(m, 0, thickness, length, thickness)
        System.arraycopy(m, 0, modelMatrix, 0, 16)
        drawUnitCube(if (isLeg) sideTextureId else limbTextureId)
    }

    private fun drawUnitCube(textureId: Int) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(mvpUniform, 1, false, mvpMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(texUniform, 0)

        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, 0, unitCubeBuffer)

        GLES20.glEnableVertexAttribArray(texAttr)
        GLES20.glVertexAttribPointer(texAttr, 2, GLES20.GL_FLOAT, false, 0, unitTexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)

        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDisableVertexAttribArray(texAttr)
    }

    private fun rebuildTexturesIfNeeded(force: Boolean) {
        val ids = IntArray(4)
        if (force || frontTextureId == 0) {
            GLES20.glGenTextures(4, ids, 0)
            frontTextureId = ids[0]
            sideTextureId = ids[1]
            bodyTextureId = ids[2]
            limbTextureId = ids[3]
        } else {
            ids[0] = frontTextureId
            ids[1] = sideTextureId
            ids[2] = bodyTextureId
            ids[3] = limbTextureId
        }

        val theme = getTheme()
        val mainColor = when (theme) {
            VisorTheme.CYAN -> Color.parseColor("#26A69A")
            VisorTheme.PINK -> Color.parseColor("#EC4899")
            VisorTheme.GREEN -> Color.parseColor("#22C55E")
            VisorTheme.AMBER -> Color.parseColor("#F59E0B")
        }
        val darkColor = Color.parseColor("#115E59")

        uploadBitmapTexture(ids[0], createFrontConsoleBitmap(mainColor))
        uploadBitmapTexture(ids[1], createSideVentBitmap(darkColor))
        uploadBitmapTexture(ids[2], createSolidBitmap(mainColor))
        uploadBitmapTexture(ids[3], createSolidBitmap(darkColor))
    }

    private fun createFrontConsoleBitmap(bodyColor: Int): Bitmap {
        val w = 256
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bodyColor)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A2E")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        c.drawRect(3f, 3f, w - 3f, h - 3f, ink)

        val screen = RectF(28f, 24f, w - 28f, 132f)
        val scrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E3F6F1") }
        c.drawRoundRect(screen, 14f, 14f, scrPaint)
        c.drawRoundRect(screen, 14f, 14f, ink)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F2A2E") }
        c.drawCircle(92f, 74f, 9f, eyePaint)
        c.drawCircle(164f, 74f, 9f, eyePaint)

        val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A2E")
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        if (getSpeaking()) {
            c.drawCircle(128f, 100f, 11f, mouthPaint)
        } else {
            c.drawArc(RectF(104f, 84f, 152f, 110f), 15f, 150f, false, mouthPaint)
        }

        // D-pad & buttons
        val dpadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15") }
        c.drawRect(54f, 174f, 94f, 188f, dpadPaint)
        c.drawRect(67f, 161f, 81f, 201f, dpadPaint)
        c.drawRect(54f, 174f, 94f, 188f, ink)
        c.drawRect(67f, 161f, 81f, 201f, ink)

        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22C55E") }
        c.drawCircle(186f, 184f, 14f, redPaint)
        c.drawCircle(186f, 184f, 14f, ink)
        c.drawCircle(156f, 166f, 8f, bluePaint)
        c.drawCircle(206f, 158f, 8f, greenPaint)

        return bmp
    }

    private fun createSideVentBitmap(colorInt: Int): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(colorInt)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F2A2E") }
        for (row in 0..2) {
            for (col in 0..2) {
                c.drawCircle(36f + col * 24f, 36f + row * 24f, 5f, dotPaint)
            }
        }
        return bmp
    }

    private fun createSolidBitmap(colorInt: Int): Bitmap {
        return Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(colorInt)
        }
    }

    private fun uploadBitmapTexture(texId: Int, bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
    }

    private fun compileShader(type: Int, code: String): Int {
        return GLES20.glCreateShader(type).also { s ->
            GLES20.glShaderSource(s, code)
            GLES20.glCompileShader(s)
        }
    }
}
