package com.mecanico.obd.ui

import android.app.Activity
import android.content.Context
import android.content.Intent

/** Abre el menú de compartir de Android (WhatsApp, correo, notas...) con un texto. */
fun compartirTexto(ctx: Context, asunto: String, texto: String) {
    val envio = Intent(Intent.ACTION_SEND)
    envio.type = "text/plain"
    envio.putExtra(Intent.EXTRA_SUBJECT, asunto)
    envio.putExtra(Intent.EXTRA_TEXT, texto)
    val selector = Intent.createChooser(envio, asunto)
    if (ctx !is Activity) selector.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(selector)
    } catch (e: Exception) {
        // Si no hay ninguna app para compartir, no pasa nada.
    }
}
