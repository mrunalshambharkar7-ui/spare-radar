package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import com.example.data.PartLot
import com.example.data.PartOrder
import com.example.data.PartRequest
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PlatformBridges {

    fun shareTextToWhatsApp(context: Context, message: String, chooserTitle: String = "Share via WhatsApp") {
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(whatsappIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                chooserTitle
            )
            try {
                context.startActivity(fallback)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "No messaging app found on this device.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchUpiPayment(
        context: Context,
        payeeVpa: String = "spareradar.midc@upi",
        payeeName: String = "SpareRadar MIDC Escrow",
        amountInr: Int,
        transactionNote: String,
    ): Boolean {
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", payeeVpa)
            .appendQueryParameter("pn", payeeName)
            .appendQueryParameter("am", amountInr.toString())
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", transactionNote.take(80))
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "UPI app not installed. Order payment marked Ready/Held in-app.",
                Toast.LENGTH_SHORT
            ).show()
            false
        }
    }

    fun buildWhatsAppMenuMessage(langCode: String): String = when (langCode) {
        "hi" -> """
            *SpareRadar — MIDC नागपुर स्पेयर पार्ट रडार*
            आपको क्या चाहिए? नीचे एक विकल्प चुनें:
            1) 🔴 पार्ट खोजें (AI) — फोटो, वॉइस नोट या पार्ट नंबर भेजें
            2) 🛒 लॉट ब्राउज़ करें — हिंगना, बुटीबोरी, MIHAN के उपलब्ध लॉट देखें
            3) ➕ लॉट बेचें — फोटो भेजें और 30 सेकंड में लिस्ट करें
        """.trimIndent()
        "mr" -> """
            *SpareRadar — MIDC नागपूर स्पेअर पार्ट रडार*
            तुम्हाला काय हवे आहे? एक पर्याय निवडा:
            1) 🔴 पार्ट शोधा (AI) — फोटो, व्हॉइस नोट किंवा पार्ट नंबर पाठवा
            2) 🛒 लॉट पहा — हिंगणा, बुटीबोरी, MIHAN मधील उपलब्ध लॉट पहा
            3) ➕ लॉट विका — फोटो पाठवा आणि 30 सेकंदात लिस्ट करा
        """.trimIndent()
        else -> """
            *SpareRadar — MIDC Nagpur Spare Part Radar*
            What do you need? Reply with an option:
            1) 🔴 Find a part (AI) — send a photo, voice note or part number
            2) 🛒 Browse lots — view ready stock in Hingna, Butibori & MIHAN
            3) ➕ Sell a lot — snap a photo & list idle stock in seconds
        """.trimIndent()
    }

    fun buildBroadcastMessage(req: PartRequest, langCode: String): String {
        val urgencyTag = when (req.urgency) {
            "line_down" -> "🚨 LINE DOWN"
            "today" -> "🟠 TODAY"
            else -> "🟢 THIS WEEK"
        }
        val equiv = if (req.equivalents.isNotEmpty()) req.equivalents.joinToString(", ") else "-"
        val requesterLabel = if (req.anonymousMode) "Verified unit (No-Names mode)" else "Cluster Member"
        return when (langCode) {
            "hi" -> """
                *SpareRadar अनुरोध* [$urgencyTag]
                पार्ट: ${req.partType} ${req.brand} ${req.modelNumber}
                साइज/स्पेक: ${req.sizeSpec.ifBlank { "-" }}
                समतुल्य (Equivalents): $equiv
                क्षेत्र: MIDC ${req.zone} | प्रेषक: $requesterLabel
                नोट: ${req.originalNote}
                
                1-टैप जवाब दें:
                ✅ उपलब्ध है (Have it)  |  ⏱️ X घंटे में मिलेगा  |  ❌ नहीं है
            """.trimIndent()
            "mr" -> """
                *SpareRadar विनंती* [$urgencyTag]
                पार्ट: ${req.partType} ${req.brand} ${req.modelNumber}
                साइज/स्पेक: ${req.sizeSpec.ifBlank { "-" }}
                सममूल्य (Equivalents): $equiv
                झोन: MIDC ${req.zone} | पाठवणारा: $requesterLabel
                टीप: ${req.originalNote}
                
                1-टॅप उत्तर द्या:
                ✅ उपलब्ध आहे (Have it)  |  ⏱️ X तासात मिळेल  |  ❌ नाही
            """.trimIndent()
            else -> """
                *SpareRadar Request* [$urgencyTag]
                Part: ${req.partType} ${req.brand} ${req.modelNumber}
                Size/Spec: ${req.sizeSpec.ifBlank { "-" }}
                Equivalents: $equiv
                Zone: MIDC ${req.zone} | From: $requesterLabel
                Note: ${req.originalNote}
                
                Reply with one tap:
                ✅ Have it  |  ⏱️ Can get in X hrs  |  ❌ No
            """.trimIndent()
        }
    }

    fun buildLotShareMessage(lot: PartLot, langCode: String): String {
        val sellerLine = if (lot.visibility == "anonymous") lot.anonymousLabel else "${lot.sellerName} (GST Verified)"
        return when (langCode) {
            "hi" -> "*SpareRadar लॉट*: ${lot.partName} (${lot.brand} ${lot.modelNumber})\nकीमत: ₹${lot.priceInr} | मात्रा: ${lot.quantity} | स्थिति: ${lot.condition}\nविक्रेता: $sellerLine • ${lot.distanceKm} किमी"
            "mr" -> "*SpareRadar लॉट*: ${lot.partName} (${lot.brand} ${lot.modelNumber})\nकिंमत: ₹${lot.priceInr} | प्रमाण: ${lot.quantity} | स्थिती: ${lot.condition}\nविक्रेता: $sellerLine • ${lot.distanceKm} किमी"
            else -> "*SpareRadar Lot*: ${lot.partName} (${lot.brand} ${lot.modelNumber})\nPrice: ₹${lot.priceInr} | Qty: ${lot.quantity} | Condition: ${lot.condition}\nSeller: $sellerLine • ${lot.distanceKm} km"
        }
    }

    fun buildOrderOtpMessage(order: PartOrder): String = """
        *SpareRadar Dispatch & OTP*
        Part: ${order.partTitle} (Qty ${order.quantity})
        Rider: ${order.riderName} (${order.riderVehicle}, ${order.riderPhone})
        Pickup OTP: *${order.pickupOtp}*
        Delivery OTP: *${order.deliveryOtp}*
        Total: ₹${order.totalInr} (${order.upiStatus.uppercase()})
    """.trimIndent()

    fun decodeScaledBitmap(context: Context, uri: Uri, maxDimPx: Int = 1024): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream: InputStream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            while (max(origW, origH) / sampleSize > maxDimPx * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val maxSide = max(decoded.width, decoded.height)
            if (maxSide <= maxDimPx) return decoded
            val ratio = maxDimPx.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } catch (_: Exception) {
            null
        }
    }

    data class CsvLotRow(
        val partName: String,
        val category: String,
        val brand: String,
        val modelNumber: String,
        val sizeSpec: String,
        val condition: String,
        val quantity: Int,
        val priceInr: Int,
        val zone: String,
    )

    fun parseCsvLots(rawText: String, defaultZone: String = "Hingna"): List<CsvLotRow> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val dataLines = if (lines.first().lowercase().contains("part") && lines.first().lowercase().contains("price")) {
            lines.drop(1)
        } else {
            lines
        }
        return dataLines.mapNotNull { line ->
            val cols = line.split(",").map { it.trim().removeSurrounding("\"") }
            if (cols.size < 2) return@mapNotNull null
            val partName = cols.getOrNull(0).orEmpty().take(120)
            if (partName.length < 2) return@mapNotNull null
            val category = cols.getOrNull(1)?.lowercase()?.takeIf { it.isNotBlank() } ?: "other"
            val brand = cols.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Generic"
            val model = cols.getOrNull(3).orEmpty()
            val size = cols.getOrNull(4).orEmpty()
            val condition = cols.getOrNull(5)?.lowercase()?.takeIf { it in listOf("new", "used", "refurbished") } ?: "new"
            val qty = cols.getOrNull(6)?.toIntOrNull()?.coerceIn(1, 10000) ?: 1
            val price = cols.getOrNull(7)?.replace("₹", "")?.replace(",", "")?.toIntOrNull()?.coerceIn(0, 50000000) ?: 500
            val zone = cols.getOrNull(8)?.takeIf { it.isNotBlank() } ?: defaultZone
            CsvLotRow(partName, category, brand, model, size, condition, qty, price, zone)
        }
    }
}
