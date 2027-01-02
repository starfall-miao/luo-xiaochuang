package com.luoxiaochuang.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri

const val REPOSITORY_URL = "https://github.com/starfall-miao/luo-xiaochuang"
const val GUIDE_URL = "$REPOSITORY_URL#安装"
const val SHIZUKU_URL = "https://shizuku.rikka.app/"

fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
