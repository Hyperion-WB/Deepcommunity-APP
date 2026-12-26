package top.deepcommunity.app.ui.post

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.data.model.PostActionReceipt

class EditorWeakNetworkRecoveryTest {
    private val id = "67bf5d81-5208-4edb-a4e6-97ac534f3284"
    private fun ticket(kind: EditorWriteKind = EditorWriteKind.PUBLISH, capable: Boolean = true) =
        EditorWriteTicket("member-A", id, kind, capable)

    @Test fun restorationStoresIdentifiersAndProtocolOnly() {
        val t = ticket()
        assertEquals(listOf("member-A", id, "PUBLISH", "true"), t.pack())
        assertEquals(t, EditorWriteTicket.restore(t.pack()))
        assertNull(EditorWriteTicket.restore(arrayListOf("", id, "PUBLISH", "true")))
        assertNull(EditorWriteTicket.restore(arrayListOf("a", "bad", "PUBLISH", "true")))
    }
    @Test fun exactOwnerEndpointResultDistinguishesSavingAndPublishing() {
        assertEquals(EditorReconcile.PUBLISHED, ticket().classify(200, PostActionReceipt(id,"published"), false))
        assertEquals(EditorReconcile.SAVED, ticket(EditorWriteKind.SAVE_DRAFT).classify(200,PostActionReceipt(id,"draft"), false))
        assertEquals(EditorReconcile.CHANGED, ticket().classify(200,PostActionReceipt(id,"draft"), false))
        assertEquals(EditorReconcile.CHANGED, ticket().classify(200,PostActionReceipt(id,"deleted"), true))
    }
    @Test fun neverTrustWrongRowUnexpectedStateOrMalformedSuccess() {
        assertEquals(EditorReconcile.UNKNOWN, ticket().classify(200,PostActionReceipt("other","published"), true))
        assertEquals(EditorReconcile.UNKNOWN, ticket().classify(200,PostActionReceipt(id,"other"), true))
        assertEquals(EditorReconcile.UNKNOWN, ticket().classify(200,null, true))
        assertEquals(EditorReconcile.UNKNOWN, ticket().classify(403,PostActionReceipt(id,"published"), true))
    }
    @Test fun oldServer404IsNotANegativeReceiptEvenIfItWasUpgradedLater() {
        assertEquals(EditorReconcile.UNKNOWN, ticket(capable=false).classify(404,null,true))
        assertEquals(EditorReconcile.UNKNOWN, ticket().classify(404,null,false))
        assertEquals(EditorReconcile.CHECKED_MISSING, ticket().classify(404,null,true))
    }
    @Test fun timeoutAndMalformedSuccessAreNotDefinitiveRejections() {
        for (code in listOf(null, 200, 408, 409, 500, 502, 503)) assertFalse(isDefiniteEditorRejection(code))
        for (code in listOf(400, 403, 413, 422)) assertTrue(isDefiniteEditorRejection(code))
    }
}
