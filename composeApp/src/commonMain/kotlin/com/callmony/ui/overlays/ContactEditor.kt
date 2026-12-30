package com.callmony.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.UiStore
import com.callmony.lib.displayName
import com.callmony.lib.requestContactsWrite
import com.callmony.lib.samePhone
import com.callmony.lib.uid
import com.callmony.model.DeviceContact
import com.callmony.model.DeviceEmail
import com.callmony.model.DevicePhone
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.Sheet
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Field
import com.callmony.ui.kit.IconBtn
import com.callmony.ui.kit.MdiIcon
import com.callmony.ui.kit.Spinner
import com.callmony.ui.kit.Toasts
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* ContactEditor / ContactCreator — the IN-APP editor (v1.5.4+): the OS
   external editor was replaced. First/Middle/Last + Company; phone rows
   with label cycling mobile→work→home→other and the default star; email
   rows; creator accepts prefilled phone/name; zero-lag save.
   Port of src/overlays/ContactEditor.tsx. */

private val LABEL_CYCLE = listOf("mobile", "work", "home", "other")
private val LABEL_ICON = mapOf(
    "mobile" to "cellphone",
    "work" to "briefcase-outline",
    "home" to "home-outline",
    "other" to "phone-outline",
    "main" to "phone",
    "office" to "domain",
)

private data class PhoneRow(val label: String, val number: String, val key: String = uid())
private data class EmailRow(val label: String, val address: String, val key: String = uid())

/** Everything the form edits; shared by the editor and the creator. */
private class ContactForm(c: DeviceContact?, prefillPhone: String? = null, prefillName: String? = null, favourite: String? = null) {
    var given by mutableStateOf(c?.givenName ?: prefillName ?: "")
    var middle by mutableStateOf(c?.middleName ?: "")
    var family by mutableStateOf(c?.familyName ?: "")
    var company by mutableStateOf(c?.company ?: "")
    var phones by mutableStateOf(
        c?.phones?.map { PhoneRow(it.label, it.number) }?.ifEmpty { null } ?: listOf(PhoneRow("mobile", prefillPhone ?: "")),
    )
    var emails by mutableStateOf(c?.emails?.map { EmailRow(it.label, it.address) }.orEmpty())

    /** Row key of the starred number; null = no favourite (the first is dialled). */
    var starred by mutableStateOf(favourite?.let { fav -> phones.find { samePhone(it.number, fav, AppStore.state.settings.countryCode) }?.key })

    val hasName get() = given.isNotBlank() || family.isNotBlank() || middle.isNotBlank() || company.isNotBlank()
    val validPhones get() = phones.filter { p -> p.number.count { it.isDigit() } >= 3 }
    val validEmails get() = emails.filter { it.address.isNotBlank() }
    val name get() = listOf(given.trim(), middle.trim(), family.trim()).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { company.trim() }
}

@Composable
fun ContactEditorOverlay(recordID: String) {
    val pop = { UiStore.pop() }
    val contact = AppStore.state.deviceContacts.find { it.recordID == recordID }
    var attempt by remember { mutableStateOf(0) }
    var timedOut by remember { mutableStateOf(false) }

    /* opened before the contact list arrived: wait for it, then offer a retry */
    LaunchedEffect(contact == null, attempt) {
        if (contact == null) {
            timedOut = false
            delay(6000)
            timedOut = true
        }
    }

    if (contact == null) {
        Sheet(title = t("ce.editContact"), onBack = pop) {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!timedOut) Spinner(26)
                else {
                    Text(t("ce.loadFailed"), fontSize = F.small.sp, color = C().red)
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn(small = true, label = t("act.retry"), onPress = { attempt++; AppStore.refreshDeviceContacts() })
                        Btn(small = true, label = t("act.cancel"), variant = "secondary", onPress = pop)
                    }
                }
            }
        }
        return
    }

    val form = remember(recordID) { ContactForm(contact, favourite = AppStore.contactXOf(recordID)?.primaryPhone) }
    ContactFormSheet(
        title = t("ce.editContact"),
        subtitle = displayName(contact),
        form = form,
        onBack = pop,
        write = {
            Platform.contacts.updateContact(
                recordID,
                form.given.trim(), form.middle.trim().ifEmpty { null }, form.family.trim(), form.company.trim().ifEmpty { null },
                form.validPhones.map { it.number.trim() to it.label },
                form.validEmails.map { it.address.trim() to it.label },
            ).let { ok -> if (ok) recordID else null }
        },
        onSaved = {
            AppStore.patchDeviceContact(recordID) { old ->
                old.copy(
                    displayName = form.name.ifEmpty { form.validPhones.first().number },
                    givenName = form.given.trim(),
                    middleName = form.middle.trim().ifEmpty { null },
                    familyName = form.family.trim(),
                    company = form.company.trim().ifEmpty { null },
                    phones = form.validPhones.map { DevicePhone(uid(), it.label, it.number.trim()) },
                    emails = form.validEmails.map { DeviceEmail(uid(), it.label, it.address.trim()) },
                )
            }
            Toasts.toast(t("ce.contactUpdated"))
            pop()
        },
    )
}

@Composable
fun ContactCreatorOverlay(prefillPhone: String?, prefillName: String?) {
    val pop = { UiStore.pop() }
    val form = remember { ContactForm(null, prefillPhone, prefillName) }
    ContactFormSheet(
        title = t("ce.newContact"),
        subtitle = null,
        form = form,
        onBack = pop,
        write = {
            Platform.contacts.createContact(
                form.given.trim(), form.middle.trim().ifEmpty { null }, form.family.trim(), form.company.trim().ifEmpty { null },
                form.validPhones.map { it.number.trim() to it.label },
                form.validEmails.map { it.address.trim() to it.label },
            )
        },
        onSaved = { id ->
            AppStore.addDeviceContactToList(
                DeviceContact(
                    recordID = id,
                    displayName = form.name,
                    givenName = form.given.trim(),
                    middleName = form.middle.trim().ifEmpty { null },
                    familyName = form.family.trim(),
                    company = form.company.trim().ifEmpty { null },
                    phones = form.validPhones.map { DevicePhone(uid(), it.label, it.number.trim()) },
                    emails = form.validEmails.map { DeviceEmail(uid(), it.label, it.address.trim()) },
                ),
            )
            Toasts.toast(t("ce.contactSaved"))
            pop()
        },
    )
}

@Composable
private fun ContactFormSheet(
    title: String,
    subtitle: String?,
    form: ContactForm,
    onBack: () -> Unit,
    /** Runs off the main thread; returns the record id, or null on failure. */
    write: () -> String?,
    onSaved: (String) -> Unit,
) {
    val C = C()
    var saving by remember { mutableStateOf(false) }

    fun save() {
        if (form.validPhones.isEmpty()) {
            Toasts.toast(t("ce.atLeastOnePhone"), "error")
            return
        }
        saving = true
        AppStore.scope.launch {
            val id = if (requestContactsWrite()) runCatching { write() }.getOrNull() else null
            withContext(Dispatchers.Main) {
                saving = false
                if (id == null) {
                    Toasts.toast(t("cd.saveFailed"), "error")
                    return@withContext
                }
                val star = form.validPhones.find { it.key == form.starred }?.number?.trim()
                if (star != null) AppStore.setPrimaryPhone(id, star)
                else if (AppStore.contactXOf(id)?.primaryPhone != null) AppStore.clearPrimaryPhone(id)
                onSaved(id)
            }
        }
    }

    Sheet(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        footer = {
            Btn(
                label = t("act.saveContact"),
                onPress = { save() },
                disabled = !form.hasName || form.validPhones.isEmpty() || saving,
                loading = saving,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { Field(label = t("ce.firstName"), value = form.given, onChangeText = { form.given = it }) }
                Box(Modifier.weight(1f)) { Field(label = t("ce.middleName"), value = form.middle, onChangeText = { form.middle = it }) }
            }
            Field(label = t("ce.lastName"), value = form.family, onChangeText = { form.family = it })
            Field(label = t("ce.company"), value = form.company, onChangeText = { form.company = it })

            Text(t("cd.phones"), fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C.sub, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
            form.phones.forEach { row ->
                key(row.key) {
                    val starred = form.starred == row.key
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LabelButton(row.label, LABEL_ICON[row.label] ?: "phone-outline") {
                            form.phones = form.phones.map { if (it.key == row.key) it.copy(label = nextLabel(it.label)) else it }
                        }
                        Box(Modifier.weight(1f)) {
                            Field(
                                value = row.number,
                                onChangeText = { v -> form.phones = form.phones.map { if (it.key == row.key) it.copy(number = v) else it } },
                                keyboardType = "phone-pad",
                                placeholder = t("ce.phonePlaceholder"),
                            )
                        }
                        Row(Modifier.padding(bottom = 12.dp)) {
                            IconBtn(
                                if (starred) "star" else "star-outline",
                                { form.starred = if (starred) null else row.key },
                                size = 38, color = if (starred) C.amber else C.faint,
                            )
                            if (form.phones.size > 1) {
                                IconBtn("close", { form.phones = form.phones.filter { it.key != row.key } }, size = 38, color = C.sub)
                            }
                        }
                    }
                }
            }
            Row(Modifier.padding(bottom = 14.dp)) {
                Btn(small = true, label = t("ce.addPhone"), icon = "phone-plus", variant = "soft", onPress = { form.phones = form.phones + PhoneRow("mobile", "") })
            }

            Text(t("cd.emails"), fontSize = F.small.sp, fontWeight = FontWeight.SemiBold, color = C.sub, modifier = Modifier.padding(bottom = 6.dp))
            form.emails.forEach { row ->
                key(row.key) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LabelButton(row.label, "email-outline") {
                            form.emails = form.emails.map { if (it.key == row.key) it.copy(label = nextLabel(it.label)) else it }
                        }
                        Box(Modifier.weight(1f)) {
                            Field(
                                value = row.address,
                                onChangeText = { v -> form.emails = form.emails.map { if (it.key == row.key) it.copy(address = v) else it } },
                                keyboardType = "email-address",
                                placeholder = t("ce.emailPlaceholder"),
                            )
                        }
                        Box(Modifier.padding(bottom = 12.dp)) {
                            IconBtn("close", { form.emails = form.emails.filter { it.key != row.key } }, size = 38, color = C.sub)
                        }
                    }
                }
            }
            Row(Modifier.padding(bottom = 10.dp)) {
                Btn(small = true, label = t("ce.addEmail"), icon = "email-plus-outline", variant = "soft", onPress = { form.emails = form.emails + EmailRow("home", "") })
            }
        }
    }
}

private fun nextLabel(label: String): String = LABEL_CYCLE[(LABEL_CYCLE.indexOf(label) + 1) % LABEL_CYCLE.size]

/** The phone's own label words, translated; a custom label shows as typed. */
internal fun phoneLabel(label: String): String =
    if (label in LABEL_ICON) t("cd.$label") else label.ifBlank { t("cd.other") }

/** Tap cycles mobile, work, home, other. */
@Composable
private fun LabelButton(label: String, icon: String, onPress: () -> Unit) {
    val C = C()
    Row(
        Modifier
            .padding(bottom = 12.dp, end = 4.dp)
            .height(48.dp)
            .widthIn(max = 104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(C.chip)
            .clickable { onPress() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        MdiIcon(icon, 16, C.sub)
        Text(phoneLabel(label), fontSize = F.tiny.sp, color = C.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
