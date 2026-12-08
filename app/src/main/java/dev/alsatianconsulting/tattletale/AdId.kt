package dev.alsatianconsulting.tattletale

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * The Google advertising ID, read the way Google's own client library does:
 * bind Play services' identifier service and ask it. No SDK, no network.
 * Must not run on the main thread.
 */
object AdId {
    private const val ACTION = "com.google.android.gms.ads.identifier.service.START"
    private const val DESCRIPTOR = "com.google.android.gms.ads.identifier.internal.IAdvertisingIdService"

    fun read(c: Context): String {
        check(Looper.myLooper() != Looper.getMainLooper()) { "AdId.read on the main thread" }
        val queue = LinkedBlockingQueue<IBinder>(1)
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder) { queue.offer(service) }
            override fun onServiceDisconnected(name: ComponentName?) {}
        }
        val intent = Intent(ACTION).setPackage("com.google.android.gms")
        val bound = runCatching { c.bindService(intent, conn, Context.BIND_AUTO_CREATE) }.getOrDefault(false)
        if (!bound) return "no Google Play services"
        return try {
            val binder = queue.poll(5, TimeUnit.SECONDS) ?: return "Play services did not answer"
            val id = call(binder, 1) { it.readString() }
            val limited = call(binder, 2) { it.readInt() != 0 }
            when {
                id == null -> "unavailable"
                id.all { it == '0' || it == '-' } -> "$id (deleted in Settings)"
                limited == true -> "$id (limit ad tracking on)"
                else -> id
            }
        } catch (e: Exception) {
            "unavailable: ${e.javaClass.simpleName}"
        } finally {
            runCatching { c.unbindService(conn) }
        }
    }

    private fun <T> call(b: IBinder, code: Int, read: (Parcel) -> T): T? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            if (code == 2) data.writeInt(1)
            b.transact(code, data, reply, 0)
            reply.readException()
            read(reply)
        } finally {
            data.recycle()
            reply.recycle()
        }
    }
}
