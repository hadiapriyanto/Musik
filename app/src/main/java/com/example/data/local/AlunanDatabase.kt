package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.DownloadStatus
import com.example.data.model.TrackEntity
import com.example.data.model.TrackSource

class TrackTypeConverters {
    @TypeConverter
    fun fromSource(value: TrackSource): String = value.name

    @TypeConverter
    fun toSource(value: String): TrackSource = runCatching { TrackSource.valueOf(value) }.getOrDefault(TrackSource.STREAMING)

    @TypeConverter
    fun fromDownloadStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.NONE)
}

@Database(entities = [TrackEntity::class], version = 1, exportSchema = false)
@TypeConverters(TrackTypeConverters::class)
abstract class AlunanDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao

    companion object {
        @Volatile
        private var INSTANCE: AlunanDatabase? = null

        fun getInstance(context: Context): AlunanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlunanDatabase::class.java,
                    "alunan_music.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object SeedCatalog {
    /**
     * Curated public-domain/example streaming tracks served over HTTPS (SoundHelix)
     * with real-time synchronized Indonesian companion cues so users can test playback,
     * real-time lyrics scrolling, equalizer DSP, and offline downloads immediately.
     */
    val featuredStreamingTracks: List<TrackEntity> = listOf(
        TrackEntity(
            id = "stream_senja_pesisir",
            title = "Senja di Pesisir",
            artist = "Alunan Kolektif",
            album = "Gelombang Tropis",
            durationMs = 372_000L,
            source = TrackSource.STREAMING,
            uriOrUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            artworkRef = "cover_sunset",
            isFavorite = true,
            lrcLyrics = """
                [00:00.00]♪ Intro — Ombak sore perlahan menyapa
                [00:08.00]Langit berubah jadi tembaga dan jingga
                [00:15.50]Angin laut membawa hangat kenangan lama
                [00:23.00]Langkah kecil di pasir yang mulai dingin
                [00:31.00]Biarkan melodi ini menenangkan hari
                [00:39.00]Semua resah hanyut bersama pasang
                [00:47.50]Kita duduk diam menghitung cahaya terakhir
                [00:56.00]Nada akustik mengalir pelan di udara
                [01:05.00]♪ Jeda instrumen — Biarkan telinga bernapas
                [01:16.00]Di ujung cakrawala malam mulai datang
                [01:25.00]Tapi hangat senja masih tersimpan rapi
                [01:35.00]Putar perlahan, nikmati setiap detik ini
                [01:46.00]Alunan lembut menemani pulang
                [01:58.00]♪ Outro — Suara pantai memudar tenang
            """.trimIndent()
        ),
        TrackEntity(
            id = "stream_hujan_malam",
            title = "Neon & Hujan Malam",
            artist = "Loka Sintetis",
            album = "Kota Tanpa Tidur",
            durationMs = 425_000L,
            source = TrackSource.STREAMING,
            uriOrUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            artworkRef = "cover_midnight",
            lrcLyrics = """
                [00:00.00]♪ Intro — Rintik hujan di kaca jendela
                [00:09.00]Lampu jalan memantul di aspal yang basah
                [00:17.50]Langkah kota melambat tepat tengah malam
                [00:26.00]Synthesizer berbisik di antara detik waktu
                [00:35.00]Secangkir hangat dan headphone di telinga
                [00:44.00]Biarkan dunia luar berputar sendiri
                [00:53.00]Ritme ini menjaga fokus tetap jernih
                [01:03.00]Setiap bass turun terasa tenang di dada
                [01:14.00]♪ Bagian instrumental — Cahaya biru di kejauhan
                [01:28.00]Malam bukan tentang sepi yang datang
                [01:38.00]Malam adalah ruang untuk kembali mendengar diri
                [01:49.00]Terus melaju di bawah awan perak
                [02:02.00]♪ Alunan mengalir hingga fajar
            """.trimIndent()
        ),
        TrackEntity(
            id = "stream_kabut_pinus",
            title = "Kabut Rimba Pagi",
            artist = "Aruna Ambient",
            album = "Napas Pegunungan",
            durationMs = 344_000L,
            source = TrackSource.STREAMING,
            uriOrUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
            artworkRef = "cover_emerald",
            lrcLyrics = """
                [00:00.00]♪ Intro — Embun menetes dari daun pinus
                [00:10.00]Sinar pertama menembus kabut tipis
                [00:19.00]Hening hutan terasa hidup dan dekat
                [00:28.50]Tarik napas dalam, lepaskan semua beban
                [00:38.00]Langkah pelan di atas tanah basah
                [00:48.00]Harmoni hijau mengisi seluruh ruang
                [00:58.00]♪ Interlude — Cahaya emas di sela pepohonan
                [01:12.00]Tidak perlu terburu mengejar apa pun
                [01:22.00]Hari yang baru selalu punya ruang tenang
                [01:33.00]Dengarkan alunan yang tumbuh perlahan
                [01:45.00]Semua kembali ringan seperti udara pagi
            """.trimIndent()
        ),
        TrackEntity(
            id = "stream_orbit_fajar",
            title = "Orbit Fajar",
            artist = "Nadia Elektronik",
            album = "Frekuensi 04",
            durationMs = 302_000L,
            source = TrackSource.STREAMING,
            uriOrUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
            artworkRef = "cover_midnight",
            lrcLyrics = """
                [00:00.00]♪ Sinyal pagi mulai menyala perlahan
                [00:08.50]Bintang terakhir memudar di timur
                [00:16.50]Denyut drum membawa semangat baru
                [00:25.00]Satu langkah kecil memulai cerita
                [00:34.00]Naikkan volume, rasakan getarannya
                [00:43.00]Hari ini terbuka luas di depan mata
                [00:52.00]♪ Drop instrumental — Energi mengalir
                [01:08.00]Terbang rendah mengikuti arus suara
                [01:19.00]Simpan lagu ini untuk perjalanan nanti
                [01:30.00]Selalu siap bahkan saat tanpa sinyal
            """.trimIndent()
        ),
        TrackEntity(
            id = "stream_langkah_santai",
            title = "Langkah Santai",
            artist = "Surya Lo-Fi",
            album = "Akhir Pekan",
            durationMs = 353_000L,
            source = TrackSource.STREAMING,
            uriOrUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
            artworkRef = "cover_sunset",
            lrcLyrics = """
                [00:00.00]♪ Intro — Akhir pekan tanpa alarm
                [00:09.00]Cahaya pagi masuk lewat tirai tipis
                [00:18.00]Tidak ada jadwal yang perlu dikejar
                [00:27.00]Hanya alunan hangat dan udara segar
                [00:36.50]Coba ganti tema sesuai suasana hatimu
                [00:46.00]Atur equalizer hingga terasa paling pas
                [00:55.50]♪ Solo lembut — Ritme akhir pekan
                [01:10.00]Senyum kecil cukup untuk memulai hari
                [01:22.00]Biarkan musik menemani setiap jeda
            """.trimIndent()
        )
    )
}
