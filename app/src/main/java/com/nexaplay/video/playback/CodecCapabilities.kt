package com.nexaplay.video.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

data class CodecSupportEntry(
    val formatName: String,
    val mimeType: String,
    val hardwareDecoders: List<String>,
    val softwareDecoders: List<String>,
    val libVlcSoftwareSupported: Boolean,
    val supports10BitHardware: Boolean = false,
    val notes: String = ""
)

data class DeviceMediaCapabilities(
    val videoCodecs: List<CodecSupportEntry>,
    val audioCodecs: List<CodecSupportEntry>,
    val eac3PassthroughSupported: Boolean,
    val maxAudioChannels: Int,
    val audioOutputSummary: String,
    val deviceAbi: String
)

object CodecCapabilities {
    fun inspect(context: Context): DeviceMediaCapabilities {
        val allCodecs = try {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.toList()
        } catch (_: Throwable) {
            emptyList()
        }

        val videoSpecs = listOf(
            Triple("H.264 / AVC", "video/avc", "All profiles via HW or LibVLC FFmpeg"),
            Triple("H.265 / HEVC (8-bit & 10-bit)", "video/hevc", "10-bit Main10 checked via profile capabilities"),
            Triple("VP8", "video/x-vnd.on2.vp8", "WebM & Matroska"),
            Triple("VP9", "video/x-vnd.on2.vp9", "WebM, MP4 & MKV"),
            Triple("AV1", "video/av01", "HW on modern SoCs or LibVLC dav1d SW"),
            Triple("MPEG-4 / DivX / Xvid", "video/mp4v-es", "AVI, MP4 & MKV via LibVLC FFmpeg"),
            Triple("MPEG-1 / MPEG-2", "video/mpeg2", "MPG, VOB, TS & M2TS via LibVLC FFmpeg"),
            Triple("VC-1 / WMV", "video/wvc1", "WMV & ASF via LibVLC FFmpeg"),
            Triple("MJPEG", "video/mjpeg", "AVI & MOV via LibVLC FFmpeg")
        )

        val audioSpecs = listOf(
            Triple("AAC / HE-AAC", "audio/mp4a-latm", "MP4, MKV, M4V, TS"),
            Triple("EAC3 / Dolby Digital Plus", "audio/eac3", "Mandatory LibVLC FFmpeg SW decode + multichannel stereo downmix"),
            Triple("AC3 / Dolby Digital", "audio/ac3", "LibVLC FFmpeg SW decode + HW if exposed"),
            Triple("DTS / DTS-HD", "audio/vnd.dts", "LibVLC FFmpeg SW decode (core DTS)"),
            Triple("TrueHD", "audio/true-hd", "LibVLC FFmpeg SW decode"),
            Triple("MP3", "audio/mpeg", "MP4, AVI, MKV"),
            Triple("FLAC", "audio/flac", "Lossless MKV, MP4"),
            Triple("Opus", "audio/opus", "WebM, MKV"),
            Triple("Vorbis", "audio/vorbis", "WebM, MKV"),
            Triple("ALAC", "audio/alac", "MOV, MP4, M4V via LibVLC FFmpeg")
        )

        val videoEntries = videoSpecs.map { (label, mime, note) ->
            buildEntry(allCodecs, label, mime, note, check10BitHevc = (mime == "video/hevc"))
        }
        val audioEntries = audioSpecs.map { (label, mime, note) ->
            buildEntry(allCodecs, label, mime, note, check10BitHevc = false)
        }

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var eac3Passthrough = false
        var maxChannels = 2
        val outputNames = mutableListOf<String>()

        if (am != null) {
            val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (d in devices) {
                outputNames.add(deviceTypeLabel(d.type))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val encs = d.encodings
                    if (encs.contains(AudioFormat.ENCODING_E_AC3) || encs.contains(AudioFormat.ENCODING_E_AC3_JOC)) {
                        eac3Passthrough = true
                    }
                }
                val ch = d.channelCounts.maxOrNull() ?: 2
                if (ch > maxChannels) maxChannels = ch
            }
        }

        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val outSummary = if (outputNames.isEmpty()) "Built-in Speaker (Stereo)" else outputNames.distinct().joinToString(", ")

        return DeviceMediaCapabilities(
            videoCodecs = videoEntries,
            audioCodecs = audioEntries,
            eac3PassthroughSupported = eac3Passthrough,
            maxAudioChannels = maxChannels,
            audioOutputSummary = outSummary,
            deviceAbi = abi
        )
    }

    private fun buildEntry(
        codecs: List<MediaCodecInfo>,
        label: String,
        mime: String,
        note: String,
        check10BitHevc: Boolean
    ): CodecSupportEntry {
        val hw = mutableListOf<String>()
        val sw = mutableListOf<String>()
        var hevc10BitHw = false

        for (info in codecs) {
            if (info.isEncoder) continue
            val matchedMime = info.supportedTypes.firstOrNull { it.equals(mime, ignoreCase = true) } ?: continue
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                val n = info.name.lowercase()
                !n.startsWith("omx.google.") && !n.startsWith("c2.android.") && !n.contains("ffmpeg")
            }
            if (isHw) {
                hw.add(info.name)
                if (check10BitHevc) {
                    try {
                        val caps = info.getCapabilitiesForType(matchedMime)
                        val has10 = caps.profileLevels.any {
                            it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 ||
                                it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 ||
                                it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus
                        }
                        if (has10) hevc10BitHw = true
                    } catch (_: Throwable) {
                    }
                }
            } else {
                sw.add(info.name)
            }
        }

        return CodecSupportEntry(
            formatName = label,
            mimeType = mime,
            hardwareDecoders = hw.distinct(),
            softwareDecoders = sw.distinct(),
            libVlcSoftwareSupported = true,
            supports10BitHardware = hevc10BitHw,
            notes = note
        )
    }

    private fun deviceTypeLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Audio"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Audio"
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
        else -> "Audio Output"
    }
}
