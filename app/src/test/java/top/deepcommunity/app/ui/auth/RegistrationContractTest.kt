package top.deepcommunity.app.ui.auth

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class RegistrationContractTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val id = "a".repeat(43)
    private val proof = "local-proof." + "p".repeat(43)

    @Test fun `challenge token uses exact server form and cannot submit invalid code`() {
        assertEquals("local.$id.AB234", registrationChallengeToken(id, "ab234"))
        assertNull(registrationChallengeToken(id, "IO012"))
        assertNull(registrationChallengeToken(id, "AB23"))
        assertNull(registrationChallengeToken("bad", "AB234"))
    }

    @Test fun `proof binds normalized email and six digit OTP`() {
        assertEquals(proof, registrationOtpToken(proof, "a@example.com", " A@Example.Com ", "123456"))
        assertNull(registrationOtpToken(proof, "a@example.com", "b@example.com", "123456"))
        assertNull(registrationOtpToken(proof, "a@example.com", "a@example.com", "1234"))
        assertNull(registrationOtpToken("local.$id.AB234", "a@example.com", "a@example.com", "123456"))
    }

    @Test fun `email send and final request use separate captcha roles`() {
        val challenge = "local.$id.AB234"
        val send = json.parseToJsonElement(json.encodeToString(RegistrationEmailRequest("a@example.com", captchaToken = challenge))).jsonObject
        assertEquals("register", send["purpose"]!!.jsonPrimitive.content)
        assertEquals(challenge, send["captcha_token"]!!.jsonPrimitive.content)
        val response = json.decodeFromString<RegistrationEmailResponse>(
            """{"message":"sent","registration_proof":"$proof","cooldown_seconds":60,"expires_in":600}"""
        )
        assertEquals(proof, response.proof)
        val register = json.parseToJsonElement(json.encodeToString(RegistrationRequest(
            username = "fixture", email = "a@example.com", password = "Synthetic909",
            inviteCode = null, emailCode = "123456", captchaToken = response.proof
        ))).jsonObject
        assertEquals(proof, register["captcha_token"]!!.jsonPrimitive.content)
        assertEquals("123456", register["email_code"]!!.jsonPrimitive.content)
        val noEmail = json.parseToJsonElement(json.encodeToString(RegistrationRequest(
            username = "fixture", email = "a@example.com", password = "Synthetic909", captchaToken = challenge
        ))).jsonObject
        assertEquals(challenge, noEmail["captcha_token"]!!.jsonPrimitive.content)
    }

    @Test fun `client validates new account inputs without weakening server rules`() {
        assertNull(registrationFieldError("测试账号", "foo@example.com", "GoodPass809", "GoodPass809"))
        assertNotNull(registrationFieldError("ab", "foo@example.com", "GoodPass809", "GoodPass809"))
        assertNotNull(registrationFieldError("valid", "foo@example.com", "valid1234", "valid1234"))
        assertNotNull(registrationFieldError("valid", "foo@example.com", "fooGood123", "fooGood123"))
        assertNotNull(registrationFieldError("valid", "foo@example.com", "中文Good123", "中文Good123"))
        assertNotNull(registrationFieldError("valid", "foo@example.com", "GoodPass809", "different"))
    }

    @Test fun `server cooldown protects resend and clamps malformed values`() {
        assertEquals(60, registrationRetrySeconds("60", ""))
        assertEquals(21, registrationRetrySeconds(null, "验证码已发送，请 21 秒后再试"))
        assertEquals(3600, registrationRetrySeconds("100000", ""))
        assertEquals(0, registrationRetrySeconds("-1", ""))
    }
}
