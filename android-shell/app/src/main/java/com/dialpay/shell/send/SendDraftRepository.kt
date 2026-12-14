package com.dialpay.shell.send

import com.dialpay.shell.SettingsStore
import com.dialpay.shell.payment.RecipientMethod

interface SendDraftRepository {
    fun loadDefaultMethod(): RecipientMethod
    fun saveDefaultMethod(method: RecipientMethod)
}

class LocalSendDraftRepository(
    private val settingsStore: SettingsStore,
) : SendDraftRepository {
    override fun loadDefaultMethod(): RecipientMethod {
        return runCatching { RecipientMethod.valueOf(settingsStore.loadDefaultMethod()) }
            .getOrElse { RecipientMethod.UpiId }
    }

    override fun saveDefaultMethod(method: RecipientMethod) {
        settingsStore.saveDefaultMethod(method.name)
    }
}

