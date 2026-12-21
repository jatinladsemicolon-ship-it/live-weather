package com.jaydippatel.liveweather.alarmclockModule.presentation.alarmsound

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.adapter.AlarmSoundAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.AlarmSoundViewModel
import com.jaydippatel.liveweather.databinding.ActivityAlarmSoundBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AlarmSoundActivity : BaseActivity<ActivityAlarmSoundBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAlarmSoundBinding
        get() = ActivityAlarmSoundBinding::inflate

    private val viewModel: AlarmSoundViewModel by viewModels()
    private lateinit var listAdapter: AlarmSoundAdapter
    private var mediaPlayer: MediaPlayer? = null

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModel.onCustomSoundPicked(uri.toString(), displayNameFor(uri))
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            listAdapter = AlarmSoundAdapter { sound ->
                viewModel.onSoundSelected(sound.uri)
                preview(sound.uri)
            }
            rvSounds.layoutManager = LinearLayoutManager(this@AlarmSoundActivity)
            rvSounds.adapter = listAdapter
            appToolbar.setLeftIcon(R.drawable.ic_back)
            appToolbar.setTitle(getString(R.string.alarm_set_sound_title))
            appToolbar.setConfirmAction { viewModel.onConfirmClicked() }
            rowAddSound.setOnClickListener {
                pickAudio.launch(arrayOf("audio/*"))
            }

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch { viewModel.events.collect(::handleEvent) }
                }
            }
        }
    }

    private fun render(state: AlarmSoundUiState) {
        listAdapter.submit(state.sounds, state.selectedUri)
    }

    private fun handleEvent(event: AlarmSoundViewModel.Event) {
        when (event) {
            AlarmSoundViewModel.Event.CustomSoundFailed ->
                showToast(getString(R.string.alarm_custom_sound_failed))
            is AlarmSoundViewModel.Event.Preview -> preview(event.uri)
            is AlarmSoundViewModel.Event.Confirmed -> {
                setResult(
                    RESULT_OK,
                    Intent()
                        .putExtra(AlarmSoundViewModel.EXTRA_SELECTED_URI, event.uri)
                        .putExtra(AlarmSoundViewModel.EXTRA_SELECTED_NAME, event.name)
                )
                finish()
            }
        }
    }

    private fun displayNameFor(uri: Uri): String {
        contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val raw = cursor.getString(0).orEmpty()
                if (raw.isNotBlank()) return raw.substringBeforeLast('.').ifBlank { raw }
            }
        }
        return uri.lastPathSegment
            ?.substringBeforeLast('.')
            ?.ifBlank { null }
            ?: getString(R.string.alarm_add_new_sound)
    }

    private fun preview(uri: String) {
        stopPreview()
        if (uri == Alarm.SILENT_URI || uri.isBlank()) return
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(this@AlarmSoundActivity, Uri.parse(uri))
                setOnPreparedListener { start() }
                prepareAsync()
            }
        }
    }

    private fun stopPreview() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }

    override fun onStop() {
        stopPreview()
        super.onStop()
    }
}
