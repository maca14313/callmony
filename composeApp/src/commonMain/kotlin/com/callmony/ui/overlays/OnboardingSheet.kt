package com.callmony.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.currentLang
import com.callmony.i18n.t
import com.callmony.lib.AppStore
import com.callmony.lib.Backup
import com.callmony.model.COUNTRY_CODES
import com.callmony.model.CURRENCIES
import com.callmony.platform.Platform
import com.callmony.theme.F
import com.callmony.ui.components.LanguageSheet
import com.callmony.ui.components.PickOption
import com.callmony.ui.components.PickSheet
import com.callmony.ui.kit.Btn
import com.callmony.ui.kit.C
import com.callmony.ui.kit.SettingRow
import com.callmony.ui.kit.Toaster
import com.callmony.ui.kit.Toasts

/** First run: language, currency, country, or bring everything back from a
 *  backup file. Sits outside the shell, so it pads the system bars itself. */
@Composable
fun OnboardingSheet() {
    val C = C()
    val settings = AppStore.state.settings
    var picker by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(C.canvas).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(56.dp))
            com.callmony.ui.LogoTile(64, corner = 18)
            Text(t("ob.welcome"), fontSize = F.hero.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = C.ink, modifier = Modifier.padding(top = 24.dp))
            Text(t("ob.hint"), fontSize = F.body.sp, lineHeight = 23.sp, color = C.sub, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))

            SettingRow("translate", t("st.language"), currentLang().native) { picker = "lang" }
            SettingRow("cash-multiple", t("st.currency"), settings.currency) { picker = "currency" }
            SettingRow("phone-outline", t("st.countryCode"), COUNTRY_CODES.find { it.code == settings.countryCode }?.let { com.callmony.lib.ltr("+${it.dial}") }) { picker = "country" }
        }
        Btn(
            label = t("ob.getStarted"),
            onPress = { AppStore.updateSettings { it.copy(onboarded = true) } },
            modifier = Modifier.fillMaxWidth(),
        )
        Btn(
            label = t("ob.haveBackup"),
            variant = "ghost",
            onPress = {
                Platform.share.pickFile("*/*") { text ->
                    if (text == null) return@pickFile
                    val data = Backup.parse(text)
                    if (data == null) Toasts.toast(t("bkp.notValidBackup"), "error")
                    else {
                        RestoreFlow.apply(data, "merge")
                        AppStore.updateSettings { it.copy(onboarded = true) }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }

    when (picker) {
        "lang" -> LanguageSheet { picker = null }
        "currency" -> PickSheet(t("st.currency"), CURRENCIES.map { PickOption(it.code, it.label, it.code) }, settings.currency, { picker = null }, ::customCurrency) { v ->
            AppStore.updateSettings { it.copy(currency = v) }
        }
        "country" -> PickSheet(t("st.countryCode"), COUNTRY_CODES.map { PickOption(it.code, it.name, com.callmony.lib.ltr("+${it.dial}")) }, settings.countryCode, { picker = null }) { v ->
            AppStore.updateSettings { it.copy(countryCode = v) }
        }
    }
    Toaster()
}

/** A currency that is not on the list: its three-letter code is enough. */
internal fun customCurrency(typed: String): PickOption? =
    typed.uppercase().takeIf { it.length == 3 && it.all { c -> c in 'A'..'Z' } }?.let { PickOption(it, it) }
