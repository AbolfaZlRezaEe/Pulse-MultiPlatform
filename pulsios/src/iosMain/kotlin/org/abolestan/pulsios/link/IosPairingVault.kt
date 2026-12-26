package org.abolestan.pulsios.link

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import okio.FileSystem
import okio.Path
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

internal class IosPairingVault(
    private val fileSystem: FileSystem,
    private val directory: Path,
) : PairingVault {
    private companion object {
        const val SERVICE = "org.abolestan.pulsios"
        const val ACCOUNT = "viewer-link"
        const val FILE_NAME = "viewer-link.bin"
    }

    override fun read(): ByteArray? = keychainRead()
        ?: runCatching { fileSystem.read(directory / FILE_NAME) { readByteArray() } }.getOrNull()

    override fun write(data: ByteArray) {
        if (keychainWrite(data)) {
            fileSystem.delete(directory / FILE_NAME, mustExist = false)
            return
        }
        fileSystem.createDirectories(directory)
        fileSystem.write(directory / FILE_NAME) { write(data) }
    }

    private fun keychainRead(): ByteArray? = memScoped {
        val result = alloc<CFTypeRefVar>()
        val status = query(mapOf(kSecReturnData to kCFBooleanTrue)) { SecItemCopyMatching(it, result.ptr) }
        if (status != errSecSuccess) return@memScoped null
        val data = CFBridgingRelease(result.value) as? NSData ?: return@memScoped null
        data.bytes?.readBytes(data.length.toInt())
    }

    private fun keychainWrite(data: ByteArray): Boolean {
        query(emptyMap()) { SecItemDelete(it) }
        val content = data.usePinned { NSData.create(bytes = it.addressOf(0), length = data.size.convert()) }
        val stored = CFBridgingRetain(content)
        return try {
            val attributes = mapOf(
                kSecValueData to stored,
                kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            )
            query(attributes) { SecItemAdd(it, null) } == errSecSuccess
        } finally {
            CFRelease(stored)
        }
    }

    private fun <T> query(
        extra: Map<CFStringRef?, CFTypeRef?>,
        block: (CFDictionaryRef?) -> T,
    ): T {
        val service = CFBridgingRetain(SERVICE)
        val account = CFBridgingRetain(ACCOUNT)
        val dictionary = CFDictionaryCreateMutable(
            null,
            0,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )
        CFDictionaryAddValue(dictionary, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(dictionary, kSecAttrService, service)
        CFDictionaryAddValue(dictionary, kSecAttrAccount, account)
        extra.forEach { (key, value) -> CFDictionaryAddValue(dictionary, key, value) }
        return try {
            block(dictionary)
        } finally {
            CFRelease(dictionary)
            CFRelease(service)
            CFRelease(account)
        }
    }
}
