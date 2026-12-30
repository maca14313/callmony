package com.callmony.ui.overlays

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Backup
import com.callmony.lib.PersistedData
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.BottomSheet
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Confirm
import com.callmony.ui.kit.HostSheets
import com.callmony.ui.kit.MenuRow
import com.callmony.ui.kit.Toasts

/** The one way back from a backup: check it, say what is inside, then merge or
 *  replace. Used by Settings (file or pasted text). */
object RestoreFlow {
    fun fromFile() {
        Platform.share.pickFile("*/*") { text -> if (text != null) offer(text) }
    }

    fun offer(text: String) {
        val data = Backup.parse(text)
        if (data == null) Toasts.toast(t("bkp.notValidBackup"), "error") else choose(data)
    }

    private fun choose(data: PersistedData) = HostSheets.push { close ->
        BottomSheet(title = t("bkp.restoreBackup"), onClose = close) {
            Column {
                Text(summary(data), fontSize = F.small.sp, color = C().sub, modifier = Modifier.padding(bottom = 8.dp))
                MenuRow("plus", t("bkp.mergeIn"), t("bkp.mergeModeHint")) { close(); apply(data, "merge") }
                MenuRow("restore", t("bkp.eraseAndRestore"), t("bkp.replaceMsg"), danger = true) {
                    close()
                    Confirm.ask(t("bkp.replaceTitle"), t("bkp.replaceMsg"), t("bkp.eraseAndRestore"), danger = true) { ok ->
                        if (ok) apply(data, "replace")
                    }
                }
            }
        }
    }

    fun summary(d: PersistedData): String = t(
        "bkp.foundChoose",
        mapOf(
            "e" to d.entries.count { it.deletedAt == null }.toString(),
            "l" to d.lists.count { it.deletedAt == null }.toString(),
            "n" to d.notes.count { it.deletedAt == null }.toString(),
            "r" to d.reminders.count { it.deletedAt == null }.toString(),
        ),
    )

    fun apply(data: PersistedData, mode: String) {
        AppStore.restoreBackup(data, mode)
        Toasts.toast(t("bkp.restored"))
    }
}
