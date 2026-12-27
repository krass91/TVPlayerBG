package com.tvplayerbg.app.player

import android.content.Context
import android.os.Handler
import androidx.media3.decoder.av1.Dav1dLibrary
import androidx.media3.decoder.av1.Libdav1dVideoRenderer
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * ExoPlayer renderers tuned for IPTV / 4K channels.
 *
 * Platform MediaCodec decoders (including hardware HEVC Main10 for 4K) stay first. When the box has
 * no decoder for the audio track (very common for AC-3 / E-AC-3 / DTS in 4K streams) or for AV1
 * video, the bundled FFmpeg audio and dav1d AV1 software decoders are added as fallbacks. This lets
 * 4K channels show hardware-decoded video with decoded audio even without switching to MPV.
 */
class TvRenderersFactory(context: Context) : DefaultRenderersFactory(context) {

    init {
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON)
        setEnableDecoderFallback(true)
        setEnableAudioFloatOutput(true)
    }

    companion object {
        /**
         * True while an automatic-mode 4K/UHD channel is played. In that case the hardware video
         * decoders are the only MediaCodec video decoders offered to ExoPlayer: if none of them
         * accepts the stream (4K H.264 on an HEVC-only box, unusual 10-bit/HDR profiles, ...),
         * ExoPlayer raises a decoder error right away and the controller hands the stream to MPV
         * instead of silently decoding 4K in software (audio plays, picture stays black).
         */
        @Volatile
        var uhdHardwareOnly: Boolean = false
    }

    private val hardwareOnlyVideoSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
        all.filter { it.hardwareAccelerated && !it.softwareOnly }
    }

    private fun addAv1Renderer(
        out: ArrayList<Renderer>,
        joiningTimeMs: Long,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener
    ) {
        runCatching {
            if (Dav1dLibrary.isAvailable()) {
                out.add(
                    Libdav1dVideoRenderer(
                        joiningTimeMs,
                        eventHandler,
                        eventListener,
                        Libdav1dVideoRenderer.THREAD_COUNT_DECODER_DEFAULT
                    )
                )
            }
        }
    }

    private fun addFfmpegAudioRenderer(
        out: ArrayList<Renderer>,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        audioSink: AudioSink
    ) {
        runCatching {
            if (FfmpegLibrary.isAvailable()) {
                out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
            }
        }
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>
    ) {
        if (extensionRendererMode == EXTENSION_RENDERER_MODE_PREFER) {
            addAv1Renderer(out, allowedVideoJoiningTimeMs, eventHandler, eventListener)
        }
        val videoSelector = if (uhdHardwareOnly) hardwareOnlyVideoSelector else mediaCodecSelector
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            videoSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out
        )
        if (extensionRendererMode == EXTENSION_RENDERER_MODE_ON) {
            addAv1Renderer(out, allowedVideoJoiningTimeMs, eventHandler, eventListener)
        }
    }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>
    ) {
        if (extensionRendererMode == EXTENSION_RENDERER_MODE_PREFER) {
            addFfmpegAudioRenderer(out, eventHandler, eventListener, audioSink)
        }
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out
        )
        if (extensionRendererMode == EXTENSION_RENDERER_MODE_ON) {
            addFfmpegAudioRenderer(out, eventHandler, eventListener, audioSink)
        }
    }
}
