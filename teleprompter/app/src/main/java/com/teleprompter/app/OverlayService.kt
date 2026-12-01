package com.teleprompter.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Muestra el teleprompter como ventana flotante encima de cualquier app (WhatsApp incluido).
 * La ventana no toma el foco, así que WhatsApp sigue pudiendo grabar la nota de voz.
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private var root: FrameLayout? = null
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var scroll: ScrollView
    private lateinit var body: TextView
    private lateinit var playBtn: TextView

    private var playing = false
    private var locked = false
    private var lastFrameNanos = 0L
    private var carry = 0f
    private val density get() = resources.displayMetrics.density
    private val opacities = floatArrayOf(0.8f, 0.6f, 0.4f) // 0.8 = máximo que Android 12+ deja pasar el toque

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            if (!playing) return
            if (lastFrameNanos != 0L) {
                val dt = (now - lastFrameNanos) / 1_000_000_000f
                carry += prefs.speed * density * dt
                val whole = carry.toInt()
                if (whole > 0) {
                    carry -= whole
                    val before = scroll.scrollY
                    scroll.scrollBy(0, whole)
                    if (scroll.scrollY == before) setPlaying(false) // llegó al final
                }
            }
            lastFrameNanos = now
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_TOGGLE_PLAY -> setPlaying(!playing)
            ACTION_TOGGLE_LOCK -> setLocked(!locked)
            else -> showOverlay()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        playing = false
        Choreographer.getInstance().removeFrameCallback(frame)
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------- overlay

    private fun showOverlay() {
        if (root != null) { // ya visible: solo recarga el guion
            body.text = prefs.script
            scroll.scrollTo(0, 0)
            return
        }
        val screen = resources.displayMetrics
        val w = if (prefs.width > 0) prefs.width else (screen.widthPixels * 0.92f).toInt()
        val h = if (prefs.height > 0) prefs.height else (screen.heightPixels * 0.35f).toInt()

        params = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.x
            y = prefs.y
            alpha = opacities[prefs.opacityIndex.coerceIn(0, opacities.lastIndex)]
        }

        val view = buildView()
        root = view
        wm.addView(view, params)
    }

    private fun buildView(): FrameLayout {
        val d = density
        fun dp(v: Int) = (v * d).toInt()

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = 14 * d
            }
            clipToOutline = true
        }

        // Barra superior: asa para mover + botones
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xFF1F2937.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        val handle = label("≡", 20f).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
            gravity = Gravity.CENTER
        }
        attachDrag(handle)
        bar.addView(handle)

        fun button(text: String, onClick: () -> Unit): TextView =
            label(text, 18f).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                gravity = Gravity.CENTER
                setOnClickListener { onClick() }
            }

        playBtn = button("▶") { setPlaying(!playing) }
        bar.addView(button("⏮") { scroll.scrollTo(0, 0); setPlaying(false) })
        bar.addView(playBtn)
        bar.addView(button("−") { prefs.speed = (prefs.speed - 5f).coerceAtLeast(5f) })
        bar.addView(button("+") { prefs.speed = (prefs.speed + 5f).coerceAtMost(200f) })
        bar.addView(button("A−") { setTextSize(prefs.textSizeSp - 2f) })
        bar.addView(button("A+") { setTextSize(prefs.textSizeSp + 2f) })
        bar.addView(button("◐") { cycleOpacity() })
        bar.addView(button("🔒") { setLocked(true) })
        bar.addView(button("✕") { stopSelf() })
        column.addView(bar, LinearLayout.LayoutParams(-1, dp(44)))

        // Texto del guion
        body = TextView(this).apply {
            text = prefs.script
            setTextColor(Color.WHITE)
            textSize = prefs.textSizeSp
            setLineSpacing(0f, 1.25f)
            setPadding(dp(16), dp(12), dp(16), dp(240))
        }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(body)
        }
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val container = FrameLayout(this)
        container.addView(column, FrameLayout.LayoutParams(-1, -1))

        // Esquina para cambiar el tamaño de la ventana
        val grip = label("◢", 22f).apply { setTextColor(0xFF9CA3AF.toInt()) }
        attachResize(grip)
        container.addView(
            grip,
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.BOTTOM or Gravity.END)
        )
        return container
    }

    private fun label(text: String, size: Float) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.WHITE)
    }

    private fun attachDrag(v: View) {
        var startX = 0; var startY = 0; var touchX = 0f; var touchY = 0f
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y
                    touchX = e.rawX; touchY = e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - touchX).toInt()
                    params.y = startY + (e.rawY - touchY).toInt()
                    updateLayout()
                }
                MotionEvent.ACTION_UP -> { prefs.x = params.x; prefs.y = params.y }
            }
            true
        }
    }

    private fun attachResize(v: View) {
        var startW = 0; var startH = 0; var touchX = 0f; var touchY = 0f
        val min = (160 * density).toInt()
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startW = params.width; startH = params.height
                    touchX = e.rawX; touchY = e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = (startW + (e.rawX - touchX).toInt()).coerceAtLeast(min)
                    params.height = (startH + (e.rawY - touchY).toInt()).coerceAtLeast(min)
                    updateLayout()
                }
                MotionEvent.ACTION_UP -> { prefs.width = params.width; prefs.height = params.height }
            }
            true
        }
    }

    private fun updateLayout() { root?.let { runCatching { wm.updateViewLayout(it, params) } } }

    // ------------------------------------------------------------------ estado

    private fun setPlaying(value: Boolean) {
        playing = value
        if (::playBtn.isInitialized) playBtn.text = if (value) "⏸" else "▶"
        Choreographer.getInstance().removeFrameCallback(frame)
        if (value) {
            lastFrameNanos = 0L
            carry = 0f
            Choreographer.getInstance().postFrameCallback(frame)
        }
        notifyUpdate()
    }

    private fun setTextSize(sp: Float) {
        prefs.textSizeSp = sp.coerceIn(14f, 64f)
        body.textSize = prefs.textSizeSp
    }

    private fun cycleOpacity() {
        prefs.opacityIndex = (prefs.opacityIndex + 1) % opacities.size
        params.alpha = opacities[prefs.opacityIndex]
        updateLayout()
    }

    /**
     * Bloqueado = los toques atraviesan el teleprompter hacia WhatsApp (útil para mantener
     * pulsado el micrófono). Se desbloquea desde la notificación.
     */
    private fun setLocked(value: Boolean) {
        locked = value
        params.flags = if (value) params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        updateLayout()
        notifyUpdate()
    }

    // ------------------------------------------------------------ notificación

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Teleprompter", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
    }

    private fun notifyUpdate() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    private fun action(title: String, action: String, code: Int) = NotificationCompat.Action(
        0, title,
        PendingIntent.getService(
            this, code, Intent(this, OverlayService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    )

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Teleprompter activo")
            .setContentText(if (locked) "Bloqueado: toca \"Desbloquear\" para usarlo" else "Flotando sobre tus apps")
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .addAction(action(if (playing) "Pausar" else "Iniciar", ACTION_TOGGLE_PLAY, 1))
            .addAction(action(if (locked) "Desbloquear" else "Bloquear", ACTION_TOGGLE_LOCK, 2))
            .addAction(action("Cerrar", ACTION_STOP, 3))
            .build()

    companion object {
        const val ACTION_STOP = "com.teleprompter.app.STOP"
        const val ACTION_TOGGLE_PLAY = "com.teleprompter.app.TOGGLE_PLAY"
        const val ACTION_TOGGLE_LOCK = "com.teleprompter.app.TOGGLE_LOCK"
        private const val CHANNEL = "teleprompter"
        private const val NOTIF_ID = 1
    }
}
