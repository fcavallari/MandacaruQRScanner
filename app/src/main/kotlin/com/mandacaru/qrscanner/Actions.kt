package com.mandacaru.qrscanner

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import com.mandacaru.qrscanner.core.Action
import com.mandacaru.qrscanner.core.Classifier
import com.mandacaru.qrscanner.core.QrContent
import java.net.URISyntaxException

object Actions {

    fun perform(context: Context, action: Action, content: QrContent) {
        when (action) {
            Action.CLOSE -> Unit
            Action.COPY -> copyText(content)?.let { copy(context, it, sensitive = false) }
            Action.COPY_WIFI_PASSWORD ->
                (content as? QrContent.Wifi)?.password?.let { copy(context, it, sensitive = true) }
            else -> intentFor(action, content)?.let { start(context, it) }
        }
    }

    /** Opens one of the app's own pages, such as the privacy policy, in the browser. */
    fun openPage(context: Context, url: String) =
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))

    private fun copyText(content: QrContent): String? = when (content) {
        // Never copied: the content of a login or device-link code is an account token.
        is QrContent.AccountLink -> null
        is QrContent.Link -> content.url
        is QrContent.Crypto -> content.address
        is QrContent.Pix -> content.payload
        is QrContent.PlainText -> content.text
        is QrContent.Wifi -> content.ssid
        is QrContent.Phone -> content.number
        is QrContent.Sms -> content.message ?: content.number
        is QrContent.Contact -> content.phone ?: content.email ?: content.name
        is QrContent.OtherApp -> content.uri
    }

    private fun intentFor(action: Action, content: QrContent): Intent? = when {
        // Android matches the scheme by exact case, so no browser would take an "HTTPS://" address as is.
        action == Action.OPEN_LINK && content is QrContent.Link ->
            Intent(Intent.ACTION_VIEW, Uri.parse(content.url).normalizeScheme())
                .addCategory(Intent.CATEGORY_BROWSABLE)
        action == Action.OPEN_OTHER_APP && content is QrContent.OtherApp -> otherAppIntent(content.uri)
        action == Action.OPEN_WIFI_SETTINGS -> Intent(Settings.ACTION_WIFI_SETTINGS)
        // ACTION_DIAL only fills in the number; the person still has to press call.
        action == Action.OPEN_DIALER && content is QrContent.Phone ->
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", content.number, null))
        action == Action.OPEN_SMS && content is QrContent.Sms ->
            Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", content.number, null))
                .apply { content.message?.let { putExtra("sms_body", it) } }
        action == Action.ADD_CONTACT && content is QrContent.Contact ->
            Intent(ContactsContract.Intents.Insert.ACTION)
                .setType(ContactsContract.RawContacts.CONTENT_TYPE)
                .apply {
                    content.name?.let { putExtra(ContactsContract.Intents.Insert.NAME, it) }
                    content.phone?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
                    content.email?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
                }
        else -> null
    }

    /**
     * Opens an unknown link the way a browser would: an intent:// URI may not name a specific
     * component or carry a selector, so it can only reach apps that accept links from the web.
     */
    private fun otherAppIntent(uri: String): Intent? {
        val intent = if (uri.startsWith("intent:", ignoreCase = true)) {
            try {
                Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
            } catch (e: URISyntaxException) {
                return null
            }
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        }
        // Second line of defense: never launch an address the barrier would have blocked,
        // even if the wrapper was built so the classifier read it differently.
        val target = intent.dataString
        if (target != null && Classifier.classify(target) is QrContent.AccountLink) return null
        return intent.apply {
            component = null
            selector = null
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
    }

    private fun start(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: RuntimeException) {
            // No app for the intent, not allowed to start it, or a file: address (FileUriExposedException).
            Toast.makeText(context, R.string.no_app_for_action, Toast.LENGTH_LONG).show()
        }
    }

    private fun copy(context: Context, text: String, sensitive: Boolean) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(context.getString(R.string.app_name), text)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        // Android 13 and later show their own confirmation when something is copied.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
        }
    }
}
