package id.mizzxproject.gameboost

import android.content.Context
import android.content.Intent
import android.net.Uri

object Config {
    /**
     * GANTI dengan link kontakmu, contoh WhatsApp: "https://wa.me/6281234567890".
     * Selama masih berisi XXXX, tombol "Hubungi" otomatis disembunyikan.
     */
    const val CONTACT_URL = "https://wa.me/62XXXXXXXXXX"

    fun contactReady() = !CONTACT_URL.contains("XXXX")

    fun openContact(ctx: Context, deviceId: String) {
        val sep = if (CONTACT_URL.contains("?")) "&" else "?"
        val url = CONTACT_URL + sep + "text=" +
            Uri.encode("Halo, saya mau beli key lisensi Performance Control. ID perangkat: $deviceId")
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
    }
}
