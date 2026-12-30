package io.github.mangi.eta.agent.phone

import android.content.ContentProviderOperation
import android.content.ContentProviderResult
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.database.CursorWrapper
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean

/** 业务层共用同一 Provider 合同；普通授权与 Root 只在连接方式上不同。 */
internal interface PhoneProviderAccess {
    val callerPackage: String

    fun query(
        uri: Uri,
        columns: Array<String>,
        selection: String?,
        args: Array<String>?,
        sort: String?,
    ): Cursor?

    fun insert(uri: Uri, values: ContentValues): Uri?

    fun delete(uri: Uri, selection: String?, args: Array<String>?): Int

    fun call(uri: Uri, method: String, arg: String?, extras: Bundle): Bundle?

    fun applyBatch(
        authority: String,
        operations: ArrayList<ContentProviderOperation>,
    ): Array<ContentProviderResult>
}

internal class AppPhoneProviderAccess(
    private val resolver: ContentResolver,
    override val callerPackage: String,
) : PhoneProviderAccess {
    override fun query(
        uri: Uri,
        columns: Array<String>,
        selection: String?,
        args: Array<String>?,
        sort: String?,
    ) = resolver.query(uri, columns, selection, args, sort)

    override fun insert(uri: Uri, values: ContentValues) = resolver.insert(uri, values)

    override fun delete(uri: Uri, selection: String?, args: Array<String>?) =
        resolver.delete(uri, selection, args)

    override fun call(uri: Uri, method: String, arg: String?, extras: Bundle) =
        resolver.call(uri, method, arg, extras)

    override fun applyBatch(authority: String, operations: ArrayList<ContentProviderOperation>) =
        resolver.applyBatch(authority, operations)
}

/** app_process 不注册 App 的 ApplicationThread，必须持有显式的外部 Provider 引用。 */
internal class RootPhoneProviderAccess(private val userId: Int) : PhoneProviderAccess {
    override val callerPackage = "root"
    // AttributionSource was added in API 31. Even a field typed as that class can
    // prevent this bridge from loading on the API 27 devices we support.
    private val attribution: Any? by lazy {
        if (android.os.Build.VERSION.SDK_INT < 31) null
        else {
            val builderType = Class.forName("android.content.AttributionSource\$Builder")
            val builder = builderType.getConstructor(Int::class.javaPrimitiveType).newInstance(Process.myUid())
            builderType.getMethod("setPackageName", String::class.java).invoke(builder, callerPackage)
            builderType.getMethod("build").invoke(builder)
        }
    }
    private val manager =
        Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null)
    private val managerType = Class.forName("android.app.IActivityManager")
    private val providerType = Class.forName("android.content.IContentProvider")
    private val releaseAsUser = managerType.methods.any {
        it.name == "removeContentProviderExternalAsUser" &&
            it.parameterTypes.contentEquals(arrayOf(String::class.java, IBinder::class.java, Int::class.javaPrimitiveType))
    }

    private inner class Lease(val authority: String) : AutoCloseable {
        val token: IBinder = Binder()
        private val closed = AtomicBoolean(false)
        val provider: Any

        init {
            if (!releaseAsUser && userId != 0)
                PhoneOperation.error("PHONE_PROTOCOL_UNSUPPORTED", "当前系统不支持跨用户原生接口引用管理")
            val holder =
                invokeCompatible(
                    managerType,
                    manager,
                    "getContentProviderExternal",
                    listOf(arrayOf(authority, userId, token, "Eta"), arrayOf(authority, userId, token)),
                ) ?: PhoneOperation.error("PHONE_PROVIDER_UNAVAILABLE", "系统未提供该应用接口")
            provider =
                holder.javaClass.getField("provider").get(holder)
                    ?: PhoneOperation.error("PHONE_PROVIDER_UNAVAILABLE", "应用接口尚不可用")
        }

        fun operation(name: String, candidates: List<Array<out Any?>>): Any? =
            invokeCompatible(providerType, provider, name, candidates)

        override fun close() {
            if (closed.compareAndSet(false, true))
                invokeCompatible(
                    managerType,
                    manager,
                    if (releaseAsUser) "removeContentProviderExternalAsUser" else "removeContentProviderExternal",
                    if (releaseAsUser) listOf(arrayOf(authority, token, userId)) else listOf(arrayOf(authority, token)),
                )
        }
    }

    private fun authority(uri: Uri): String =
        uri.authority?.substringAfter('@') ?: PhoneOperation.error("INVALID_ARGUMENT", "缺少应用接口")

    private fun withoutUser(uri: Uri) = uri.buildUpon().authority(authority(uri)).build()

    private fun queryArgs(selection: String?, args: Array<String>?, sort: String? = null) =
        Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sort)
        }

    private fun identities(vararg tail: Any?): List<Array<out Any?>> = buildList {
        attribution?.let { add(arrayOf(it, *tail)) }
        add(arrayOf(callerPackage, null, *tail)) // API 30 attribution tag
        add(arrayOf(callerPackage, *tail)) // API 27–29 calling package
    }

    override fun query(
        uri: Uri,
        columns: Array<String>,
        selection: String?,
        args: Array<String>?,
        sort: String?,
    ): Cursor? {
        val lease = Lease(authority(uri))
        try {
            val cursor =
                lease.operation(
                    "query",
                    identities(withoutUser(uri), columns, queryArgs(selection, args, sort), null),
                ) as? Cursor
            if (cursor == null) {
                lease.close()
                return null
            }
            return object : CursorWrapper(cursor) {
                override fun close() {
                    try {
                        super.close()
                    } finally {
                        lease.close()
                    }
                }
            }
        } catch (failure: Throwable) {
            try {
                lease.close()
            } catch (closing: Throwable) {
                failure.addSuppressed(closing)
            }
            throw failure
        }
    }

    override fun insert(uri: Uri, values: ContentValues): Uri? =
        Lease(authority(uri)).use {
            it.operation("insert", identities(withoutUser(uri), values, Bundle()) +
                identities(withoutUser(uri), values)) as? Uri
        }

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int =
        Lease(authority(uri)).use {
            it.operation("delete", identities(withoutUser(uri), queryArgs(selection, args)) +
                identities(withoutUser(uri), selection, args)) as Int
        }

    override fun call(uri: Uri, method: String, arg: String?, extras: Bundle): Bundle? =
        Lease(authority(uri)).use {
            it.operation("call", identities(it.authority, method, arg, extras) +
                identities(method, arg, extras)) as? Bundle
        }

    @Suppress("UNCHECKED_CAST")
    override fun applyBatch(
        authority: String,
        operations: ArrayList<ContentProviderOperation>,
    ): Array<ContentProviderResult> =
        Lease(authority.substringAfter('@')).use {
            it.operation("applyBatch", identities(it.authority, operations) + identities(operations))
                as Array<ContentProviderResult>
        }

    private fun invokeCompatible(
        type: Class<*>,
        target: Any?,
        name: String,
        candidates: List<Array<out Any?>>,
    ): Any? = ProviderMethodCompatibility.invoke(type, target, name, candidates)
}
