package com.dialpay.shell.send

import com.dialpay.shell.payment.RecipientMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SendDraftViewModelTest {

    @Test
    fun applyQrPayload_sets_upi_method_and_recipient() {
        val repo = FakeSendDraftRepository()
        val vm = SendDraftViewModel(repo)

        vm.setQrPayload("upi://pay?pa=alice@upi&pn=Alice&am=25")
        val result = vm.applyQrPayload()

        assertTrue(result.isSuccess)
        assertEquals(RecipientMethod.UpiId, vm.uiState.value.method)
        assertEquals("alice@upi", vm.uiState.value.recipient)
        assertEquals("25", vm.uiState.value.amount)
    }

    @Test
    fun validateDraft_returns_error_for_invalid_data() {
        val repo = FakeSendDraftRepository()
        val vm = SendDraftViewModel(repo)

        vm.setMethod(RecipientMethod.UpiId)
        vm.setRecipient("bad-recipient")
        vm.setAmount("0")
        vm.setPin("12")

        val error = vm.validateDraft()
        assertNotNull(error)
    }

    private class FakeSendDraftRepository : SendDraftRepository {
        private var defaultMethod = RecipientMethod.UpiId

        override fun loadDefaultMethod(): RecipientMethod = defaultMethod

        override fun saveDefaultMethod(method: RecipientMethod) {
            defaultMethod = method
        }
    }
}

