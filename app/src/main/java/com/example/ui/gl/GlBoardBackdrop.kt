package com.example.ui.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.SystemClock
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.Move
import com.example.domain.model.Player
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Data snapshot synchronized safely from Compose state into the GL render thread.
 */
data class GlBoardVisualState(
  val isDarkTheme: Boolean = true,
  val activeSubBoardIndex: Int? = 4,
  val isFreeMove: Boolean = false,
  val isGameOver: Boolean = false,
  val winner: Player? = null,
  val finishedMask: Int = 0, // Bitmask of finished sub-boards (bits 0..8)
)

private data class RippleEvent(
  val normX: Float,
  val normY: Float,
  val startSec: Float,
  val colorType: Float, // 0f = X (coral), 1f = O (cyan), 2f = capture/win gold
)

/**
 * OpenGL ES 2.0 TextureView surface that renders a sleek slate-textured backdrop,
 * volumetric active-quadrant illumination, and real-time GPU chalk-dust ripple waves
 * synchronized with player moves.
 */
@Composable
fun GlBoardBackdrop(
  visualState: GlBoardVisualState,
  lastMove: Move?,
  modifier: Modifier = Modifier,
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  val glViewRef = remember { arrayOfNulls<SleekBoardTextureView>(1) }

  LaunchedEffect(visualState) {
    glViewRef[0]?.updateVisualState(visualState)
  }

  LaunchedEffect(lastMove) {
    if (lastMove != null) {
      val subRow = lastMove.subBoardIndex / 3
      val subCol = lastMove.subBoardIndex % 3
      val cellRow = lastMove.cellIndex / 3
      val cellCol = lastMove.cellIndex % 3
      val globalCol = subCol * 3 + cellCol
      val globalRow = subRow * 3 + cellRow
      val normX = (globalCol + 0.5f) / 9f
      // Flip Y for OpenGL normalized UV space (0 = bottom, 1 = top)
      val normY = 1f - (globalRow + 0.5f) / 9f
      glViewRef[0]?.triggerRipple(
        normX = normX,
        normY = normY,
        colorType = if (lastMove.player == Player.X) 0f else 1f,
      )
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glViewRef[0]?.onHostResume()
        Lifecycle.Event.ON_PAUSE -> glViewRef[0]?.onHostPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      glViewRef[0]?.shutdown()
      glViewRef[0] = null
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { context ->
      SleekBoardTextureView(context).also { view ->
        view.updateVisualState(visualState)
        glViewRef[0] = view
      }
    },
    update = { view ->
      view.updateVisualState(visualState)
    },
  )
}

private class SleekBoardTextureView(context: Context) :
  TextureView(context), TextureView.SurfaceTextureListener {

  @Volatile private var visualState = GlBoardVisualState()
  private val ripples = CopyOnWriteArrayList<RippleEvent>()
  private val startMillis = SystemClock.uptimeMillis()

  private var renderThread: GlRenderThread? = null
  @Volatile private var hostPaused = false

  init {
    isOpaque = false
    surfaceTextureListener = this
  }

  fun updateVisualState(state: GlBoardVisualState) {
    visualState = state
  }

  fun triggerRipple(normX: Float, normY: Float, colorType: Float) {
    val nowSec = (SystemClock.uptimeMillis() - startMillis) / 1000f
    ripples.add(RippleEvent(normX, normY, nowSec, colorType))
    while (ripples.size > 4) {
      ripples.removeAt(0)
    }
  }

  fun onHostPause() {
    hostPaused = true
    renderThread?.setPaused(true)
  }

  fun onHostResume() {
    hostPaused = false
    renderThread?.setPaused(false)
  }

  fun shutdown() {
    renderThread?.requestStop()
    renderThread = null
  }

  override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
    renderThread?.requestStop()
    renderThread =
      GlRenderThread(
        surfaceTexture = surface,
        width = width,
        height = height,
        startMillis = startMillis,
        stateProvider = { visualState },
        ripplesProvider = { ripples },
      ).apply {
        setPaused(hostPaused)
        start()
      }
  }

  override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
    renderThread?.updateSize(width, height)
  }

  override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
    renderThread?.requestStop()
    renderThread = null
    return true
  }

  override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

private class GlRenderThread(
  private val surfaceTexture: SurfaceTexture,
  @Volatile private var width: Int,
  @Volatile private var height: Int,
  private val startMillis: Long,
  private val stateProvider: () -> GlBoardVisualState,
  private val ripplesProvider: () -> CopyOnWriteArrayList<RippleEvent>,
) : Thread("SleekBoardGlThread") {

  @Volatile private var running = true
  @Volatile private var paused = false
  private val pauseLock = Object()

  fun updateSize(w: Int, h: Int) {
    width = w
    height = h
  }

  fun setPaused(isPaused: Boolean) {
    synchronized(pauseLock) {
      paused = isPaused
      if (!isPaused) {
        pauseLock.notifyAll()
      }
    }
  }

  fun requestStop() {
    running = false
    setPaused(false)
    runCatching { join(300L) }
  }

  override fun run() {
    var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    try {
      display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
      if (display == EGL14.EGL_NO_DISPLAY) return

      val version = IntArray(2)
      if (!EGL14.eglInitialize(display, version, 0, version, 1)) return

      val attribList =
        intArrayOf(
          EGL14.EGL_RED_SIZE, 8,
          EGL14.EGL_GREEN_SIZE, 8,
          EGL14.EGL_BLUE_SIZE, 8,
          EGL14.EGL_ALPHA_SIZE, 8,
          EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
          EGL14.EGL_NONE,
        )
      val configs = arrayOfNulls<EGLConfig>(1)
      val numConfigs = IntArray(1)
      if (!EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0)) return
      val config = configs[0] ?: return

      val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
      eglContext =
        EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
      if (eglContext == EGL14.EGL_NO_CONTEXT) return

      val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
      eglSurface = EGL14.eglCreateWindowSurface(display, config, surfaceTexture, surfaceAttribs, 0)
      if (eglSurface == EGL14.EGL_NO_SURFACE) return

      if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) return

      val program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
      if (program == 0) return

      val quadBuffer = createQuadBuffer()
      val posHandle = GLES20.glGetAttribLocation(program, "aPosition")
      val uTimeHandle = GLES20.glGetUniformLocation(program, "uTime")
      val uResolutionHandle = GLES20.glGetUniformLocation(program, "uResolution")
      val uDarkModeHandle = GLES20.glGetUniformLocation(program, "uDarkMode")
      val uActiveBoardHandle = GLES20.glGetUniformLocation(program, "uActiveBoard")
      val uFreeMoveHandle = GLES20.glGetUniformLocation(program, "uFreeMove")
      val uFinishedMaskHandle = GLES20.glGetUniformLocation(program, "uFinishedMask")
      val uWinnerHandle = GLES20.glGetUniformLocation(program, "uWinner")
      val uRipplesHandle = GLES20.glGetUniformLocation(program, "uRipples")

      val rippleFloatArray = FloatArray(16)

      while (running) {
        synchronized(pauseLock) {
          while (paused && running) {
            pauseLock.wait(250L)
          }
        }
        if (!running) break

        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, w, h)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        GLES20.glUseProgram(program)

        val nowSec = (SystemClock.uptimeMillis() - startMillis) / 1000f
        val state = stateProvider()

        GLES20.glUniform1f(uTimeHandle, nowSec)
        GLES20.glUniform2f(uResolutionHandle, w.toFloat(), h.toFloat())
        GLES20.glUniform1f(uDarkModeHandle, if (state.isDarkTheme) 1f else 0f)
        GLES20.glUniform1f(
          uActiveBoardHandle,
          if (state.isGameOver) -2f else (state.activeSubBoardIndex?.toFloat() ?: -1f),
        )
        GLES20.glUniform1f(uFreeMoveHandle, if (state.isFreeMove) 1f else 0f)
        GLES20.glUniform1f(uFinishedMaskHandle, state.finishedMask.toFloat())
        GLES20.glUniform1f(
          uWinnerHandle,
          when (state.winner) {
            Player.X -> 1f
            Player.O -> 2f
            null -> 0f
          },
        )

        val activeRipples = ripplesProvider()
        rippleFloatArray.fill(-10f)
        for (i in 0 until minOf(activeRipples.size, 4)) {
          val r = activeRipples[i]
          rippleFloatArray[i * 4] = r.normX
          rippleFloatArray[i * 4 + 1] = r.normY
          rippleFloatArray[i * 4 + 2] = r.startSec
          rippleFloatArray[i * 4 + 3] = r.colorType
        }
        GLES20.glUniform4fv(uRipplesHandle, 4, rippleFloatArray, 0)

        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posHandle)

        EGL14.eglSwapBuffers(display, eglSurface)
        sleep(16L)
      }

      GLES20.glDeleteProgram(program)
    } catch (_: Throwable) {
      // Fail gracefully if device GL context is unavailable
    } finally {
      if (display != EGL14.EGL_NO_DISPLAY) {
        EGL14.eglMakeCurrent(
          display,
          EGL14.EGL_NO_SURFACE,
          EGL14.EGL_NO_SURFACE,
          EGL14.EGL_NO_CONTEXT,
        )
        if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
        if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
        EGL14.eglTerminate(display)
      }
    }
  }

  private fun createQuadBuffer(): FloatBuffer {
    val coords = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    return ByteBuffer.allocateDirect(coords.size * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
      .put(coords)
      .apply { position(0) }
  }

  private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
    if (vs == 0) return 0
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
    if (fs == 0) return 0
    val prog = GLES20.glCreateProgram()
    GLES20.glAttachShader(prog, vs)
    GLES20.glAttachShader(prog, fs)
    GLES20.glLinkProgram(prog)
    val linkStatus = IntArray(1)
    GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return if (linkStatus[0] == GLES20.GL_TRUE) prog else 0
  }

  private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    return if (status[0] == GLES20.GL_TRUE) shader else 0
  }

  companion object {
    private const val VERTEX_SHADER =
      """
      attribute vec2 aPosition;
      varying vec2 vUv;
      void main() {
        vUv = aPosition * 0.5 + 0.5;
        gl_Position = vec4(aPosition, 0.0, 1.0);
      }
      """

    private const val FRAGMENT_SHADER =
      """
      precision mediump float;
      varying vec2 vUv;
      uniform float uTime;
      uniform vec2 uResolution;
      uniform float uDarkMode;
      uniform float uActiveBoard;
      uniform float uFreeMove;
      uniform float uFinishedMask;
      uniform float uWinner;
      uniform vec4 uRipples[4];

      float hash(vec2 p) {
        return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
      }

      float noise(vec2 p) {
        vec2 i = floor(p);
        vec2 f = fract(p);
        vec2 u = f * f * (3.0 - 2.0 * f);
        return mix(
          mix(hash(i + vec2(0.0, 0.0)), hash(i + vec2(1.0, 0.0)), u.x),
          mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
          u.y
        );
      }

      void main() {
        vec2 uv = vUv;

        // Base sleek chalkboard / slate gradient
        vec3 darkCenter = vec3(0.082, 0.125, 0.215);
        vec3 darkEdge   = vec3(0.043, 0.067, 0.125);
        vec3 lightCenter = vec3(0.975, 0.980, 0.995);
        vec3 lightEdge   = vec3(0.895, 0.918, 0.955);

        float distCenter = length(uv - vec2(0.5, 0.5));
        vec3 baseDark = mix(darkCenter, darkEdge, smoothstep(0.05, 0.85, distCenter));
        vec3 baseLight = mix(lightCenter, lightEdge, smoothstep(0.05, 0.85, distCenter));
        vec3 color = mix(baseLight, baseDark, uDarkMode);

        // Subtle organic chalk-slate micro-grain & diagonal glass sheen
        float grain = noise(uv * 110.0) * 0.035 + noise(uv * 28.0) * 0.025;
        float sheen = sin((uv.x + uv.y) * 3.14159 + uTime * 0.35) * 0.015;
        color += mix(-grain * 0.6, grain, uDarkMode) + sheen;

        // Identify which of the 9 sub-boards this fragment belongs to (row 0 = top, col 0 = left)
        float colF = clamp(floor(uv.x * 3.0), 0.0, 2.0);
        float rowF = clamp(floor((1.0 - uv.y) * 3.0), 0.0, 2.0);
        float boardIdx = rowF * 3.0 + colF;

        // Local coordinates inside the sub-board (-0.5 .. 0.5)
        vec2 subCenter = vec2((colF + 0.5) / 3.0, 1.0 - (rowF + 0.5) / 3.0);
        vec2 local = (uv - subCenter) * 3.0;
        float localDist = max(abs(local.x), abs(local.y));

        // Check if sub-board is finished via bitmask
        float bitVal = floor(mod(floor(uFinishedMask / pow(2.0, boardIdx)), 2.0));
        bool isFinished = bitVal > 0.5;

        float pulse = 0.65 + 0.35 * sin(uTime * 3.2);
        bool isTarget = abs(boardIdx - uActiveBoard) < 0.25;

        // Volumetric glow for active forced board or Free Move open boards
        if (uActiveBoard >= -1.5) {
          if (uFreeMove > 0.5 && !isFinished) {
            vec3 freeColor = mix(vec3(0.06, 0.72, 0.50), vec3(0.20, 0.83, 0.60), uDarkMode);
            float aura = smoothstep(0.55, 0.05, localDist) * 0.16 * pulse;
            float edgeGlow = smoothstep(0.36, 0.49, localDist) * 0.22 * pulse;
            color = mix(color, freeColor, aura + edgeGlow);
          } else if (isTarget && !isFinished) {
            vec3 targetColor = mix(vec3(0.96, 0.62, 0.04), vec3(0.98, 0.75, 0.14), uDarkMode);
            float aura = smoothstep(0.60, 0.05, localDist) * 0.20 * pulse;
            float edgeGlow = smoothstep(0.35, 0.49, localDist) * 0.26 * pulse;
            color = mix(color, targetColor, aura + edgeGlow);
          }
        }

        // Celebratory ambient aura on master win
        if (uWinner > 0.5) {
          vec3 winAura = uWinner < 1.5 ? vec3(0.95, 0.32, 0.44) : vec3(0.22, 0.74, 0.97);
          float sweep = 0.5 + 0.5 * sin((uv.x - uv.y) * 5.0 - uTime * 2.5);
          color = mix(color, winAura, 0.10 * sweep);
        }

        // Interactive GPU chalk-dust shockwave ripples on symbol placement
        for (int i = 0; i < 4; i++) {
          vec4 r = uRipples[i];
          float age = uTime - r.z;
          if (age > 0.0 && age < 1.15) {
            float d = distance(uv, r.xy);
            float radius = age * 0.42;
            float ring = exp(-pow((d - radius) * 26.0, 2.0));
            float fade = (1.0 - age / 1.15);
            float dustNoise = 0.65 + 0.35 * noise(uv * 90.0 + age * 4.0);
            vec3 rColor = r.w < 0.5
              ? vec3(1.0, 0.36, 0.46)
              : vec3(0.22, 0.74, 0.97);
            color += rColor * ring * fade * dustNoise * 0.55;
          }
        }

        gl_FragColor = vec4(color, 1.0);
      }
      """
  }
}
