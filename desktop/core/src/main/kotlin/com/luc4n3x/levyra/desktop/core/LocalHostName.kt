package com.luc4n3x.levyra.desktop.core

import com.sun.jna.Native
import com.sun.jna.platform.mac.SystemB
import java.net.InetAddress

private const val HOST_NAME_BYTES = 256

fun localHostName(): String? = runCatching {
    if (System.getProperty("os.name").orEmpty().startsWith("Mac")) {
        val name = ByteArray(HOST_NAME_BYTES)
        SystemB.INSTANCE.gethostname(name, name.size)
        Native.toString(name).removeSuffix(".local")
    } else {
        InetAddress.getLocalHost().hostName
    }
}.getOrNull()?.takeIf { it.isNotBlank() }
