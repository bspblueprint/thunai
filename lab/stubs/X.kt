package androidx.core.content
import android.content.Context
import android.net.Uri
import java.io.File
open class FileProvider { companion object { fun getUriForFile(c: Context, a: String, f: File): Uri = Uri.fromFile(f) } }
object ContextCompat { fun checkSelfPermission(c: Context, p: String) = c.checkSelfPermission(p); fun startForegroundService(c: Context, i: android.content.Intent) { }
  fun registerReceiver(c: Context, r: android.content.BroadcastReceiver?, f: android.content.IntentFilter, flags: Int) = c.registerReceiver(r, f)
  const val RECEIVER_EXPORTED = 2; const val RECEIVER_NOT_EXPORTED = 4 }
