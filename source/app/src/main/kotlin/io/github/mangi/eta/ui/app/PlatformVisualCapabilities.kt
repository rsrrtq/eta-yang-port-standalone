package io.github.mangi.eta.ui.app

import android.os.Build
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported

/** RuntimeShader and the Miuix blur library require API 33. */
internal fun runtimeShaderSupportedForDevice(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
