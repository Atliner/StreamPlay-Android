package io.atliner.streamplay

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

@UnstableApi
class MainActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var controlsPanel: LinearLayout
    private lateinit var urlInput: EditText
    private lateinit var subtitleUrlInput: EditText
    private lateinit var playButton: Button
    private lateinit var fullscreenButton: Button
    private lateinit var speedButton: Button
    private lateinit var audioSpinner: Spinner
    private lateinit var subtitleSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var loading: ProgressBar

    private lateinit var trackSelector: DefaultTrackSelector
    private lateinit var dataSourceFactory: DataSource.Factory
    private var player: ExoPlayer? = null
    private var isFullscreen = false
    private val audioOptions = mutableListOf<TrackOption>()
    private val subtitleOptions = mutableListOf<TrackOption>()
    private var isUpdatingSpinners = false
    private val speeds = floatArrayOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
    private var speedIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildLayout()
        initialisePlayer()
        bindActions()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isFullscreen) exitFullscreen() else finish()
            }
        })

        val sharedUrl = intent?.dataString
        if (!sharedUrl.isNullOrBlank()) {
            urlInput.setText(sharedUrl)
            play(sharedUrl)
        }
    }

    private fun buildLayout() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070A0F.toInt())
        }

        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        controlsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            setBackgroundColor(0xFF111827.toInt())
        }

        urlInput = editField("Direct video URL: mp4, mkv, m3u8, mpd, ism, rtsp")
        subtitleUrlInput = editField("Optional external subtitle URL: .srt, .vtt, .ass").apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
        }

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = rowParams(dp(10))
        }

        playButton = Button(this).apply {
            text = "Play now"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        fullscreenButton = Button(this).apply {
            text = "Fullscreen"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
        }
        speedButton = Button(this).apply {
            text = "1.0x"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f).apply {
                leftMargin = dp(6)
            }
        }

        buttonsRow.addView(playButton)
        buttonsRow.addView(fullscreenButton)
        buttonsRow.addView(speedButton)

        val tracksRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = rowParams(dp(10))
        }

        audioSpinner = Spinner(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        subtitleSpinner = Spinner(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(8)
            }
        }

        tracksRow.addView(audioSpinner)
        tracksRow.addView(subtitleSpinner)

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = rowParams(dp(8))
        }

        loading = ProgressBar(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { rightMargin = dp(8) }
        }
        statusText = TextView(this).apply {
            text = "Ready. Paste a direct stream link and press Play."
            setTextColor(0xFFCBD5E1.toInt())
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        statusRow.addView(loading)
        statusRow.addView(statusText)

        controlsPanel.addView(urlInput)
        controlsPanel.addView(subtitleUrlInput)
        controlsPanel.addView(buttonsRow)
        controlsPanel.addView(tracksRow)
        controlsPanel.addView(statusRow)

        root.addView(playerView)
        root.addView(controlsPanel)
        setContentView(root)

        setupSpinner(audioSpinner, listOf("Audio: auto"))
        setupSpinner(subtitleSpinner, listOf("Subtitles: off"))
    }

    private fun editField(hintText: String): EditText = EditText(this).apply {
        hint = hintText
        setSingleLine(true)
        setTextColor(0xFFF8FAFC.toInt())
        setHintTextColor(0xFF94A3B8.toInt())
        textSize = 14f
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun rowParams(top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = top }

    private fun initialisePlayer() {
        trackSelector = DefaultTrackSelector(this).apply {
            setParameters(
                buildUponParameters()
                    .setPreferredTextLanguage(Locale.getDefault().language)
                    .setSelectUndeterminedTextLanguage(true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            )
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_500, 30_000, 800, 1_500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        dataSourceFactory = DefaultDataSource.Factory(
            this,
            OkHttpDataSource.Factory(
                OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(20, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()
            ).setUserAgent("StreamPlay/1.0 Android")
        )

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        player = ExoPlayer.Builder(this)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .also { exo ->
                playerView.player = exo
                exo.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        loading.visibility = if (playbackState == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                        when (playbackState) {
                            Player.STATE_BUFFERING -> status("Buffering fast start…")
                            Player.STATE_READY -> {
                                refreshTracks(exo.currentTracks)
                                status("Playing. ${audioOptions.size} audio track(s), ${maxOf(subtitleOptions.size - 1, 0)} subtitle track(s) found.")
                            }
                            Player.STATE_ENDED -> status("Finished.")
                            Player.STATE_IDLE -> status("Ready.")
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        refreshTracks(tracks)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        loading.visibility = View.GONE
                        status("Playback error: ${error.errorCodeName}. Check the URL or the stream format.")
                        Toast.makeText(
                            this@MainActivity,
                            error.localizedMessage ?: error.errorCodeName,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                })
            }
    }

    private fun bindActions() {
        playButton.setOnClickListener {
            val url = urlInput.text?.toString()?.trim().orEmpty()
            if (url.isBlank()) {
                Toast.makeText(this, "Paste a direct video link first.", Toast.LENGTH_SHORT).show()
            } else {
                play(url)
            }
        }

        fullscreenButton.setOnClickListener { toggleFullscreen() }

        speedButton.setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            val speed = speeds[speedIndex]
            player?.setPlaybackSpeed(speed)
            speedButton.text = "${speed}x"
        }

        audioSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!isUpdatingSpinners) selectAudio(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        subtitleSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!isUpdatingSpinners) selectSubtitle(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun play(rawUrl: String) {
        val uri = Uri.parse(rawUrl)
        audioOptions.clear()
        subtitleOptions.clear()
        isUpdatingSpinners = true
        setupSpinner(audioSpinner, listOf("Audio: detecting…"))
        setupSpinner(subtitleSpinner, listOf("Subtitles: detecting…"))
        isUpdatingSpinners = false
        status("Opening stream and detecting tracks…")
        loading.visibility = View.VISIBLE

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMimeType(mimeTypeFor(uri.toString()))
            .build()

        val baseSource = buildMediaSource(mediaItem, uri.toString())
        val externalSubtitle = subtitleUrlInput.text?.toString()?.trim().orEmpty()
        val finalSource = if (externalSubtitle.isNotBlank()) {
            MergingMediaSource(baseSource, externalSubtitleSource(externalSubtitle))
        } else {
            baseSource
        }

        player?.apply {
            stop()
            clearMediaItems()
            setMediaSource(finalSource)
            prepare()
            playWhenReady = true
        }
    }

    private fun externalSubtitleSource(url: String): MediaSource {
        val mime = when {
            url.endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
            url.endsWith(".ssa", true) || url.endsWith(".ass", true) -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val config = MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
            .setMimeType(mime)
            .setLanguage(Locale.getDefault().language)
            .setLabel("External")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        return SingleSampleMediaSource.Factory(dataSourceFactory)
            .createMediaSource(config, C.TIME_UNSET)
    }

    private fun buildMediaSource(mediaItem: MediaItem, url: String): MediaSource = when {
        url.endsWith(".m3u8", ignoreCase = true) ->
            HlsMediaSource.Factory(dataSourceFactory).setAllowChunklessPreparation(true).createMediaSource(mediaItem)
        url.endsWith(".mpd", ignoreCase = true) ->
            DashMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
        url.endsWith(".ism", ignoreCase = true) || url.contains("/manifest", ignoreCase = true) ->
            SsMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
        url.startsWith("rtsp://", ignoreCase = true) ->
            RtspMediaSource.Factory().createMediaSource(mediaItem)
        else ->
            ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
    }

    private fun refreshTracks(tracks: Tracks) {
        val newAudio = mutableListOf<TrackOption>()
        val newSubtitles = mutableListOf(TrackOption.none("Subtitles: off", C.TRACK_TYPE_TEXT))

        tracks.groups.forEach { group ->
            val trackGroup = group.mediaTrackGroup
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> newAudio.add(
                        TrackOption(
                            label = "Audio: " + format.toHumanName(newAudio.size),
                            trackType = C.TRACK_TYPE_AUDIO,
                            trackGroup = trackGroup,
                            trackIndex = i
                        )
                    )
                    C.TRACK_TYPE_TEXT -> newSubtitles.add(
                        TrackOption(
                            label = "Sub: " + format.toHumanName(newSubtitles.size - 1),
                            trackType = C.TRACK_TYPE_TEXT,
                            trackGroup = trackGroup,
                            trackIndex = i
                        )
                    )
                }
            }
        }

        if (newAudio.isEmpty()) newAudio.add(TrackOption.none("Audio: auto", C.TRACK_TYPE_AUDIO))
        updateSpinnerIfChanged(audioSpinner, audioOptions, newAudio)
        updateSpinnerIfChanged(subtitleSpinner, subtitleOptions, newSubtitles)
    }

    private fun updateSpinnerIfChanged(
        spinner: Spinner,
        current: MutableList<TrackOption>,
        fresh: List<TrackOption>
    ) {
        if (current.map { it.label } == fresh.map { it.label }) return
        current.clear()
        current.addAll(fresh)
        isUpdatingSpinners = true
        setupSpinner(spinner, fresh.map { it.label })
        spinner.setSelection(0, false)
        isUpdatingSpinners = false
    }

    private fun setupSpinner(spinner: Spinner, labels: List<String>) {
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
    }

    private fun selectAudio(position: Int) {
        val option = audioOptions.getOrNull(position) ?: return
        val group = option.trackGroup
        if (group == null) {
            trackSelector.setParameters(
                trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            )
            return
        }
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .addOverride(TrackSelectionOverride(group, listOf(option.trackIndex)))
        )
        status("Selected ${option.label}")
    }

    private fun selectSubtitle(position: Int) {
        val option = subtitleOptions.getOrNull(position) ?: return
        val builder = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_TEXT)
        val group = option.trackGroup
        if (group == null) {
            trackSelector.setParameters(builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true))
            status("Subtitles off")
            return
        }
        trackSelector.setParameters(
            builder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .addOverride(TrackSelectionOverride(group, listOf(option.trackIndex)))
        )
        status("Selected ${option.label}")
    }

    private fun toggleFullscreen() {
        if (isFullscreen) exitFullscreen() else enterFullscreen()
    }

    private fun enterFullscreen() {
        isFullscreen = true
        controlsPanel.visibility = View.GONE
        fullscreenButton.text = "Exit"
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                )
        }
    }

    private fun exitFullscreen() {
        isFullscreen = false
        controlsPanel.visibility = View.VISIBLE
        fullscreenButton.text = "Fullscreen"
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    private fun mimeTypeFor(url: String): String? = when {
        url.endsWith(".m3u8", true) -> MimeTypes.APPLICATION_M3U8
        url.endsWith(".mpd", true) -> MimeTypes.APPLICATION_MPD
        url.endsWith(".ism", true) -> MimeTypes.APPLICATION_SS
        else -> null
    }

    private fun status(message: String) {
        statusText.text = message
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let {
            urlInput.setText(it)
            play(it)
        }
    }

    override fun onPause() {
        super.onPause()
        player?.pause()
    }

    override fun onDestroy() {
        playerView.player = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
