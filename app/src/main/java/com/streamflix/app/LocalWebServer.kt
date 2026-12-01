package com.streamflix.app

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import java.io.InputStream

class LocalWebServer(private val context: Context, port: Int = 9090) : NanoHTTPD("0.0.0.0", port) {

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri

        val response = try {
            if (uri == "/" || uri == "/index.html") {
                val inputStream: InputStream = context.assets.open("www/index.html")
                val html = inputStream.bufferedReader().use { it.readText() }
                newFixedLengthResponse(Response.Status.OK, "text/html", html)
            } else {
                val assetPath = "www" + if (uri.startsWith("/")) uri else "/$uri"
                val inputStream: InputStream = context.assets.open(assetPath)
                val mime = resolveMimeType(assetPath)
                newChunkedResponse(Response.Status.OK, mime, inputStream)
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "File not found: ${e.message}")
        }

        response.addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
        response.addHeader("Pragma", "no-cache")
        response.addHeader("Expires", "0")
        return response
    }

    private fun resolveMimeType(path: String): String {
        return when {
            path.endsWith(".html") -> "text/html"
            path.endsWith(".css") -> "text/css"
            path.endsWith(".js") -> "text/javascript"
            path.endsWith(".png") -> "image/png"
            path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
            else -> "text/plain"
        }
    }
}
