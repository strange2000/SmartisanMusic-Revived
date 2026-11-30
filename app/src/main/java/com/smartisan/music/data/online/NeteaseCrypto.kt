package com.smartisan.music.data.online

import java.math.BigInteger
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 网易云 weapi / eapi 请求体加密。
 *
 * 算法与 3.0.1 版本 APK 中的实现保持一致（见 `work/jadx_out147/sources/defpackage/fh.java`）：
 * - eapi：`/api` 前缀 + json 明文拼接摘要后做 AES-ECB，结果转大写十六进制再 URL 编码。
 * - weapi：json 先 AES-CBC（固定 key）再 AES-CBC（随机 key），随机 key 用 RSA 公钥加密成 encSecKey。
 */
internal object NeteaseCrypto {

    const val UserAgent =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0 Mobile Safari/537.36"

    private const val EapiKey = "e82ckenh8dichen8"
    private const val EapiSalt = "36cd479b6b5"
    private const val WeapiKey = "0CoJUm6Qyw8W8jud"
    private const val WeapiIv = "0102030405060708"
    private const val Alphanumeric =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val RsaPublicKeyBase64 =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDgtQn2JZ34ZC28NWYpAUd98iZ37BUrX/aKzmFbt7cl" +
            "FSs6sXqHauqKWqdtLkF2KexO40H1YTX8z2lSgBBOAxLsvaklV8k4cBFK9snQXE9/DDaFt6Rr7iVZMl" +
            "dczhC0JNgTz+SHXT6CBHuX3e9SdB1Ua44oncaTWz7OBGLbCiK45wIDAQAB"

    private val random = SecureRandom()

    fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun md5Hex(input: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(input).joinToString("") { "%02x".format(it) }

    /** eapi：返回可直接作为 POST body 的字符串。 */
    fun eapiBody(path: String, json: String): String {
        val apiPath = "/api$path"
        val digest = md5Hex(("nobody" + apiPath + "use" + json + "md5forencrypt").toByteArray(StandardCharsets.UTF_8))
        val plaintext = "$apiPath-$EapiSalt-$json-$EapiSalt-$digest"
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(EapiKey.toByteArray(StandardCharsets.UTF_8), "AES"),
        )
        val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val hex = encrypted.joinToString("") { "%02x".format(it) }.uppercase(Locale.US)
        return "params=" + urlEncode(hex)
    }

    /** weapi：返回 `params=..&encSecKey=..`。 */
    fun weapiBody(json: String, csrfToken: String): String {
        val once = aesCbcBase64(json, WeapiKey)
        val secretKey = buildString {
            repeat(16) { append(Alphanumeric[random.nextInt(Alphanumeric.length)]) }
        }
        val params = aesCbcBase64(once, secretKey)
        val encSecKey = rsaEncryptHex(secretKey)
        return "params=" + urlEncode(params) + "&encSecKey=" + urlEncode(encSecKey)
    }

    private fun aesCbcBase64(plaintext: String, key: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(WeapiIv.toByteArray(StandardCharsets.UTF_8)),
        )
        val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    private fun rsaEncryptHex(secretKey: String): String {
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(RsaPublicKeyBase64))) as RSAPublicKey
        val reversed = secretKey.toByteArray(StandardCharsets.UTF_8).reversedArray()
        // 与原 APK 一致：不用 Cipher，直接裸 RSA（Android 上 RSA/ECB/NoPadding 的行为与裸运算不同）。
        val cipherValue = BigInteger(1, reversed).modPow(publicKey.publicExponent, publicKey.modulus)
        val size = (publicKey.modulus.bitLength() + 7) / 8
        val raw = cipherValue.toByteArray()
        val source = if (raw.size > size) raw.copyOfRange(raw.size - size, raw.size) else raw
        val bytes = ByteArray(size)
        source.copyInto(bytes, size - source.size)
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
