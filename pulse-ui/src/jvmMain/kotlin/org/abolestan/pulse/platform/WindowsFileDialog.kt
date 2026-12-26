package org.abolestan.pulse.platform

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Guid.GUID
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.platform.win32.WTypes
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.awt.Window
import java.io.File

internal object WindowsFileDialog {

    private const val DIALOG_SHOW = 3
    private const val DIALOG_SET_FILE_TYPES = 4
    private const val DIALOG_SET_OPTIONS = 9
    private const val DIALOG_SET_FILE_NAME = 15
    private const val DIALOG_SET_TITLE = 17
    private const val DIALOG_GET_RESULT = 20
    private const val DIALOG_GET_RESULTS = 27
    private const val ITEMS_GET_COUNT = 7
    private const val ITEMS_GET_ITEM_AT = 8
    private const val ITEM_GET_DISPLAY_NAME = 5
    private const val FILE_SYSTEM_PATH = 0x80058000.toInt()
    private const val OPTION_OVERWRITE_PROMPT = 0x2
    private const val OPTION_FORCE_FILE_SYSTEM = 0x40
    private const val OPTION_ALLOW_MULTIPLE = 0x200
    private const val OPTION_FILE_MUST_EXIST = 0x1000
    private const val CANCELLED = 0x800704C7.toInt()
    private val DIALOG_CLASS = GUID.fromString("{dc1c5a9c-e88a-4dde-a5a1-60f82a20aef7}")
    private val FILE_OPEN_DIALOG = GUID.fromString("{d57c7288-d4ad-4768-be02-9d969532d960}")
    private val SAVE_DIALOG_CLASS = GUID.fromString("{c0b4e2f3-ba21-4773-8dba-335ec946eb8b}")
    private val FILE_SAVE_DIALOG = GUID.fromString("{84bccd23-5fde-4cdb-aea4-af64b83d78ab}")

    fun open(
        owner: Window?,
        title: String,
        extensions: Set<String>,
        allowMultiple: Boolean,
    ): List<File> = ComApartment.use(ComApartment.Mode.SINGLE_THREADED) {
        createDialog(DIALOG_CLASS, FILE_OPEN_DIALOG).use { dialog ->
            setTitle(dialog = dialog, title = title)
            dialog.call(DIALOG_SET_OPTIONS, optionsFor(allowMultiple))
            setFileTypes(dialog = dialog, pattern = patternFor(extensions))
            if (show(dialog = dialog, owner = owner)) selectedFiles(dialog) else emptyList()
        }
    }

    fun save(
        owner: Window?,
        fileName: String,
    ): File? = ComApartment.use(ComApartment.Mode.SINGLE_THREADED) {
        createDialog(SAVE_DIALOG_CLASS, FILE_SAVE_DIALOG).use { dialog ->
            dialog.call(DIALOG_SET_OPTIONS, OPTION_FORCE_FILE_SYSTEM or OPTION_OVERWRITE_PROMPT)
            dialog.call(DIALOG_SET_FILE_NAME, WString(fileName))
            if (show(dialog = dialog, owner = owner)) dialog.createFrom(DIALOG_GET_RESULT).use(::fileOf) else null
        }
    }

    fun patternFor(extensions: Set<String>): String = extensions.joinToString(separator = ";") { "*.$it" }

    private fun setTitle(
        dialog: ComObject,
        title: String,
    ) {
        if (title.isNotBlank()) dialog.call(DIALOG_SET_TITLE, WString(title))
    }

    private fun createDialog(
        dialogClass: GUID,
        dialogInterface: GUID,
    ): ComObject = ComObject.create { reference ->
        Ole32.INSTANCE.CoCreateInstance(
            dialogClass,
            null,
            WTypes.CLSCTX_INPROC_SERVER,
            dialogInterface,
            reference,
        ).toInt()
    }

    private fun optionsFor(allowMultiple: Boolean): Int =
        OPTION_FORCE_FILE_SYSTEM or OPTION_FILE_MUST_EXIST or (if (allowMultiple) OPTION_ALLOW_MULTIPLE else 0)

    private fun setFileTypes(
        dialog: ComObject,
        pattern: String,
    ) {
        wideString(pattern).use { text ->
            Memory(2L * Native.POINTER_SIZE).use { filter ->
                filter.setPointer(0, text)
                filter.setPointer(Native.POINTER_SIZE.toLong(), text)
                dialog.call(DIALOG_SET_FILE_TYPES, 1, filter)
            }
        }
    }

    private fun show(
        dialog: ComObject,
        owner: Window?,
    ): Boolean = try {
        dialog.call(DIALOG_SHOW, owner?.takeIf { it.isDisplayable }?.let(Native::getComponentPointer))
        true
    } catch (exception: WindowsNativeException) {
        if (exception.result != CANCELLED) throw exception
        false
    }

    private fun selectedFiles(dialog: ComObject): List<File> =
        dialog.createFrom(DIALOG_GET_RESULTS).use { items ->
            val count = IntByReference()
            items.call(ITEMS_GET_COUNT, count)
            (0 until count.value).map { index ->
                items.createFrom(ITEMS_GET_ITEM_AT, index).use(::fileOf)
            }
        }

    private fun fileOf(item: ComObject): File {
        val path = PointerByReference()
        item.call(ITEM_GET_DISPLAY_NAME, FILE_SYSTEM_PATH, path)
        val text: Pointer = path.value
        return try {
            File(text.getWideString(0))
        } finally {
            Ole32.INSTANCE.CoTaskMemFree(text)
        }
    }

    private fun wideString(text: String): Memory =
        Memory((text.length + 1L) * Native.WCHAR_SIZE).apply { setWideString(0, text) }
}
