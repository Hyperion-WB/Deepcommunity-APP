package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.ui.admin.*

class SuperAdminMemberContractTest {
    private val actor = "00000000-0000-4000-8000-000000000001"
    private val user = "00000000-0000-4000-8000-000000000002"
    private val member = AdminMember(user, "test_user", "样例", "user", "active")
    private val session = AdminMemberSession(actor, 7L, "Bearer fixture-only")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val content = "application/json".toMediaType()

    private fun client(reply: (Request) -> Pair<Int, String>): SuperAdminMemberApi {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val (code, body) = reply(chain.request())
            okhttp3.Response.Builder().request(chain.request()).code(code).message("fixture")
                .protocol(Protocol.HTTP_1_1).body(body.toResponseBody(content)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://example.invalid/").client(http)
            .addConverterFactory(json.asConverterFactory(content)).build().create(SuperAdminMemberApi::class.java)
    }

    private fun account(id: String = actor, role: String = "super_admin", initial: Boolean = false) =
        """{"id":"$id","role":"$role","must_change_password":$initial,"email":"not-kept@example.invalid"}"""

    private fun row(
        id: String = user, username: String = "test_user",
        role: String = "user", status: String = "active",
    ) = """{"id":"$id","username":"$username","nickname":"样例","role":"$role","status":"$status","email":"test_user@example.invalid","ip_address":"synthetic"}"""

    private fun Request.bodyJson() = json.parseToJsonElement(Buffer().also { body!!.writeTo(it) }.readUtf8()).jsonObject

    @Test fun realAdminRoutesUseBoundedQueryAndMinimizeVisibleData() = runBlocking {
        val reads = mutableListOf<String>()
        val gateway = SuperAdminMemberGateway(client { request ->
            reads.add(request.url.encodedPath)
            assertEquals(session.authorization, request.header("Authorization"))
            when (request.url.encodedPath) {
                "/api/auth/me" -> 200 to account()
                "/api/admin/users" -> {
                    assertEquals("GET", request.method)
                    assertEquals("test_user", request.url.queryParameter("search"))
                    assertEquals("20", request.url.queryParameter("offset"))
                    assertEquals("21", request.url.queryParameter("limit"))
                    assertEquals("active", request.url.queryParameter("status"))
                    val entries = (1..21).map {
                        val id = "00000000-0000-4000-8000-" + it.toString().padStart(12, '0')
                        row(id, if (it % 2 == 0) "visible_test_user_${it}" else "hidden_by_nickname_${it}")
                    }
                    200 to entries.joinToString(prefix = "[", postfix = "]")
                }
                else -> error("Unexpected endpoint")
            }
        }, { it.generation == 7L })
        val page = (gateway.search(session, " @test_user ", "active", 20) as AdminMemberResult.Ok).data
        assertEquals(10, page.rows.size) // ignore records matched by email alone
        assertEquals(40, page.nextOffset)
        val materialized = json.encodeToString(page.rows)
        assertFalse("email" in materialized)
        assertFalse("ip_address" in materialized)
        assertEquals(listOf("/api/auth/me", "/api/admin/users"), reads)
    }

    @Test fun lowerRolesWrongAccountAndInitialPasswordNeverOpenMemberData() = runBlocking {
        for ((body, expected) in listOf(
            account(role = "admin") to AdminMemberFailure.Forbidden,
            account(role = "moderator") to AdminMemberFailure.Forbidden,
            account(role = "auditor") to AdminMemberFailure.Forbidden,
            account(role = "user") to AdminMemberFailure.Forbidden,
            account(id = user) to AdminMemberFailure.SessionChanged,
            account(initial = true) to AdminMemberFailure.InitialPassword,
        )) {
            var requested = 0
            val gateway = SuperAdminMemberGateway(client { request ->
                requested++
                assertEquals("/api/auth/me", request.url.encodedPath)
                200 to body
            }, { true })
            assertEquals(AdminMemberResult.Failed(expected), gateway.search(session, "test_user", null, 0))
            assertEquals(1, requested)
        }
    }

    @Test fun stateChangeRequiresExactTypedUsernameNonPrivilegedTargetAndAllowedStatus() {
        assertTrue(canConfirmMemberAction(actor, member, AdminMemberAction.Ban, "test_user"))
        assertFalse(canConfirmMemberAction(actor, member, AdminMemberAction.Ban, "TEST_USER"))
        assertFalse(canConfirmMemberAction(actor, member, AdminMemberAction.Ban, "样例"))
        for (role in listOf("super_admin", "admin", "moderator", "auditor", "unknown")) {
            assertTrue(permittedMemberActions(actor, member.copy(role = role)).isEmpty())
        }
        assertTrue(permittedMemberActions(actor, member.copy(id = actor)).isEmpty())
        assertTrue(permittedMemberActions(actor, member.copy(status = "deleting")).isEmpty())
        assertTrue(permittedMemberActions(actor, member.copy(status = "deactivated")).isEmpty())
        assertTrue(permittedMemberActions(actor, member.copy(id = "../else")).isEmpty())
        assertEquals("probation", AdminMemberAction.Unban.wireStatus)
        assertEquals(listOf(AdminMemberAction.Unban), permittedMemberActions(actor, member.copy(status = "banned")))
        assertEquals(listOf(AdminMemberAction.Promote, AdminMemberAction.Ban), permittedMemberActions(actor, member.copy(status = "probation")))
        assertNull(adminMemberKeyword("test_user@example.invalid"))
        assertNull(adminMemberKeyword("%abc"))
    }

    @Test fun serverMutationIsOneExistingStatusWriteAfterFreshTargetChecks() = runBlocking {
        val calls = mutableListOf<String>()
        val gateway = SuperAdminMemberGateway(client { request ->
            val path = request.url.encodedPath
            calls.add(request.method + " " + path)
            assertEquals(session.authorization, request.header("Authorization"))
            when (path) {
                "/api/auth/me" -> 200 to account()
                "/api/admin/users" -> {
                    assertEquals("test_user", request.url.queryParameter("search"))
                    assertEquals("user", request.url.queryParameter("role"))
                    assertEquals("50", request.url.queryParameter("limit"))
                    200 to "[${row()}]"
                }
                "/api/admin/users/$user/status" -> {
                    assertEquals("PUT", request.method)
                    val payload = request.bodyJson()
                    assertEquals(setOf("status"), payload.keys)
                    assertEquals("banned", payload.getValue("status").jsonPrimitive.content)
                    200 to """{"status":"banned","message":"updated"}"""
                }
                else -> error("Unexpected endpoint")
            }
        }, { true })
        val success = gateway.moderate(session, member, AdminMemberAction.Ban, "test_user") as AdminMemberResult.Ok
        assertEquals("banned", success.data.status)
        assertEquals(listOf("GET /api/auth/me", "GET /api/admin/users", "PUT /api/admin/users/$user/status"), calls)
    }

    @Test fun changedAccountRenamedOrChangedRightsBetweenCheckAndWriteDropTheAction() = runBlocking {
        for (scenario in listOf("account", "rename", "status", "role", "missing")) {
            var valid = true
            var writes = 0
            val gateway = SuperAdminMemberGateway(client { request ->
                when (request.url.encodedPath) {
                    "/api/auth/me" -> 200 to account()
                    "/api/admin/users" -> {
                        if (scenario == "account") valid = false
                        200 to when (scenario) {
                            "rename" -> "[${row(username = "updated_user")}]"
                            "status" -> "[${row(status = "probation")}]"
                            "role" -> "[${row(role = "moderator")}]"
                            "missing" -> "[]"
                            else -> "[${row()}]"
                        }
                    }
                    else -> { writes++; 500 to "{}" }
                }
            }, { valid })
            val reason = if (scenario == "account") AdminMemberFailure.SessionChanged else AdminMemberFailure.TargetChanged
            assertEquals(AdminMemberResult.Failed(reason), gateway.moderate(session, member, AdminMemberAction.Ban, "test_user"))
            assertEquals(0, writes)
        }
    }

    @Test fun revokedOrUncertainOutcomeNeverBecomesSuccessOrAnAutomaticRetry() = runBlocking {
        for ((code, response, expected) in listOf(
            Triple(403, """{"detail":"forbidden"}""", AdminMemberFailure.Forbidden),
            Triple(500, """{"detail":"not sure"}""", AdminMemberFailure.NotConfirmed),
            Triple(200, """{"status":"active"}""", AdminMemberFailure.NotConfirmed),
        )) {
            var writes = 0
            val gateway = SuperAdminMemberGateway(client { req ->
                when (req.url.encodedPath) {
                    "/api/auth/me" -> 200 to account()
                    "/api/admin/users" -> 200 to "[${row()}]"
                    else -> { writes++; code to response }
                }
            }, { true })
            assertEquals(AdminMemberResult.Failed(expected), gateway.moderate(session, member, AdminMemberAction.Ban, "test_user"))
            assertEquals(1, writes)
        }
    }

    @Test fun lateWriteReceiptAfterAccountSwitchIsNotShownToNewAccount() = runBlocking {
        var valid = true
        val api = object : SuperAdminMemberApi {
            override suspend fun me(authorization: String) = Response.success(AdminMemberIdentity(actor, "super_admin"))
            override suspend fun find(authorization: String, search: String, role: String?, status: String?,
                limit: Int, offset: Int) = Response.success(listOf(member))
            override suspend fun update(authorization: String, id: String, body: AdminMemberStatusChange): Response<AdminMemberStatusReceipt> {
                assertEquals(session.authorization, authorization)
                valid = false
                return Response.success(AdminMemberStatusReceipt(body.status))
            }
        }
        assertEquals(AdminMemberResult.Failed(AdminMemberFailure.SessionChanged),
            SuperAdminMemberGateway(api, { valid }).moderate(session, member, AdminMemberAction.Ban, member.username))
    }
}
