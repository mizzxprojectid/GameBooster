package id.mizzxproject.gameboost

/** Paket: Basic gratis untuk semua pengguna; Pro, Experience, dan Lifetime berbayar (pakai key lisensi). */
enum class Tier(val label: String, val rank: Int) {
    BASIC("Basic", 0),
    PRO("Pro", 1),
    EXPERIENCE("Experience", 2),
    LIFETIME("Lifetime", 3);

    /** Lifetime = semua fitur Experience, tanpa masa berlaku. */
    fun has(f: Feature) = rank >= f.min.rank
}

/** Fitur berbayar. `min` = paket terendah yang membukanya. */
enum class Feature(val title: String, val desc: String, val min: Tier) {
    UNLIMITED_GAMES("Game favorit tanpa batas", "Basic dibatasi ${Plans.BASIC_MAX_GAMES} game favorit.", Tier.PRO),
    DISPLAY_HZ("Atur refresh rate", "Pilih 60/90/120 Hz langsung dari app.", Tier.PRO),
    AUTO_MODE("Mode Gaming Otomatis", "Boost jalan sendiri saat game bertanda Auto dibuka.", Tier.PRO),
    GAME_PROFILE("Profil per game", "Hz, Jangan Ganggu, RAM, dan crosshair berbeda untuk tiap game.", Tier.PRO),
    OVERLAY_STATS("Overlay telemetri", "RAM, suhu, baterai, dan CPU tampil melayang di atas game.", Tier.PRO),
    THEMES("Tema & AMOLED", "Pilih warna aksen dan mode hitam pekat.", Tier.PRO),
    FULL_HISTORY("Riwayat lengkap", "Daftar sesi lebih panjang dan statistik per game.", Tier.PRO),
    OVERLAY_FPS("Overlay FPS", "Laju frame layar tampil melayang di atas game.", Tier.EXPERIENCE),
    CROSSHAIR("Crosshair", "Titik bidik di tengah layar, gaya/warna/ukuran bisa diatur.", Tier.EXPERIENCE),
    FIXED_MODE("Mode Performa Tetap", "Wake lock, Hz tertinggi, dan pembersihan RAM berkala.", Tier.EXPERIENCE)
}

data class Plan(val tier: Tier, val tagline: String, val items: List<String>)

object Plans {
    const val BASIC_MAX_GAMES = 2
    const val BASIC_HISTORY_ROWS = 5

    val all = listOf(
        Plan(
            Tier.BASIC, "Gratis untuk semua pengguna",
            listOf(
                "Beranda, skor performa, dan info perangkat",
                "Telemetri live (RAM, suhu, arus)",
                "Game Space: Boost & Mainkan untuk $BASIC_MAX_GAMES game",
                "Boost 1 ketuk: tombol, Quick Settings, dan widget",
                "Profil Gaming / Seimbang / Hemat",
                "Bersihkan RAM, Jangan Ganggu, kecerahan",
                "Maksimal $BASIC_MAX_GAMES game favorit",
                "Riwayat $BASIC_HISTORY_ROWS sesi terakhir",
                "Peringatan suhu & baterai"
            )
        ),
        Plan(
            Tier.PRO, "Berbayar · berlangganan",
            listOf("Semua fitur Basic") + Feature.values().filter { it.min == Tier.PRO }.map { it.title }
        ),
        Plan(
            Tier.EXPERIENCE, "Berbayar · berlangganan",
            listOf("Semua fitur Pro") + Feature.values().filter { it.min == Tier.EXPERIENCE }.map { it.title }
        ),
        Plan(
            Tier.LIFETIME, "Berbayar · sekali bayar",
            listOf("Semua fitur Experience", "Tanpa masa berlaku, tidak perlu perpanjang")
        )
    )
}
