package top.deepcommunity.app

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import top.deepcommunity.app.ui.navigation.hasSharedImageGrant
import top.deepcommunity.app.ui.navigation.isImageShare
import top.deepcommunity.app.ui.navigation.readSharedImage
import android.os.Bundle
import android.widget.Toast
import top.deepcommunity.app.ui.navigation.ACTION_SCAN_WEBSITE
import top.deepcommunity.app.ui.navigation.ACTION_CHAT
import top.deepcommunity.app.ui.navigation.ACTION_CREATE_POST
import top.deepcommunity.app.ui.navigation.SharedText
import top.deepcommunity.app.ui.navigation.prepareSharedText

/** Use an isolated task for launcher flags; re-enter the existing app task without clearing it. */
class ExternalEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (savedInstanceState != null) return
            val source = intent ?: return
            val target = Intent(this, MainActivity::class.java).setAction(source.action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            when (source.action) {
                ACTION_CHAT, ACTION_CREATE_POST, ACTION_SCAN_WEBSITE -> startActivity(target)
                Intent.ACTION_SEND -> if (isImageShare(source.action, source.type)) {
                    val photo = source.readSharedImage()
                    if (photo == null || !hasSharedImageGrant(photo)) {
                        Toast.makeText(this, "无法读取图片，请从相册重新分享一张", Toast.LENGTH_SHORT).show()
                    } else {
                        target.type = "image/*"
                        target.clipData = ClipData.newRawUri("shared image", photo)
                        target.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        startActivity(target)
                    }
                } else when (val payload = source.readSharedText()) {
                    is SharedText.Ready -> startActivity(target.setType("text/plain").putExtra(Intent.EXTRA_TEXT, payload.text))
                    SharedText.TooLong -> Toast.makeText(this, "分享的文本太长，正文最多 20 万字", Toast.LENGTH_SHORT).show()
                    SharedText.Missing -> Unit
                }
            }
        } finally {
            finish()
        }
    }
}

/** Read neither stream/ClipData nor HTML; unsafe or malformed extras are not imported. */
internal fun Intent.readSharedText(): SharedText {
    if (action != Intent.ACTION_SEND || !type.equals("text/plain", ignoreCase = true)) return SharedText.Missing
    return try {
        prepareSharedText(getCharSequenceExtra(Intent.EXTRA_TEXT))
    } catch (_: RuntimeException) {
        SharedText.Missing
    }
}
